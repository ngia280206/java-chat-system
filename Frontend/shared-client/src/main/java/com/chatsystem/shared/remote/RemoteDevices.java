package com.chatsystem.shared.remote;

import com.chatsystem.shared.crypto.*;
import com.chatsystem.shared.model.Message;
import java.io.IOException;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.SecretKey;
import static com.chatsystem.shared.remote.RemoteService.*;

/** Local keys and verified device identity belong to one login, including in-flight requests. */
public final class RemoteDevices {
    @FunctionalInterface public interface ConfirmFingerprint {
        boolean confirm(long userId, long deviceId, String fingerprint);
    }

    private final DeviceKeyStore store;
    private final ConfirmFingerprint confirm;
    private volatile Login login;

    public RemoteDevices(DeviceKeyStore store, ConfirmFingerprint confirm) {
        this.store = store;
        this.confirm = confirm;
    }

    public void signedIn(String token, long userId) { login = new Login(token, userId); }
    public void clear() { login = null; }

    private record Version(long group, int number) {}
    private final class Login {
        final String token;
        final long user;
        final Map<Version, SecretKey> keys = new ConcurrentHashMap<>();
        KeyPair pair;
        long device;

        Login(String token, long user) { this.token = token; this.user = user; }

        synchronized void verify(RemoteService api, Scope scope) throws IOException, GeneralSecurityException {
            if (device != 0) return;
            if (pair == null) {
                try { pair = store.loadOrCreate(user); }
                catch (IOException e) {
                    throw new RemoteException("DEVICE_STORAGE", "Không thể mở kho khóa riêng của tài khoản trên máy này.");
                }
            }
            var challenge = api.request(scope, "DEVICE_REGISTER", Map.of("publicKey", encode(pair.getPublic().getEncoded())));
            if (!"RSA-OAEP-256".equals(challenge.get("algorithm"))) throw new IOException("Unknown device challenge");
            byte[] answer = crypto.openChallenge(RemoteData.bytes(challenge, "encryptedChallenge"), pair.getPrivate());
            try {
                if (answer.length != 32) throw new IOException("Invalid device challenge");
                device = RemoteData.number(api.request(scope, "DEVICE_VERIFY",
                        Map.of("challengeId", challenge.get("challengeId"), "response", encode(answer))), "deviceId");
            } finally { Arrays.fill(answer, (byte) 0); }
        }
    }

    private final GroupCryptoService crypto = new GroupCryptoService();

    private Login verified(RemoteService api, Scope scope) throws IOException, GeneralSecurityException {
        Login captured = login;
        if (captured == null || !captured.token.equals(scope.token()) || !api.current(scope)) {
            throw new IOException("Login has changed");
        }
        captured.verify(api, scope);
        return captured;
    }

    String identity(RemoteService api, Scope scope) throws IOException, GeneralSecurityException {
        Login local = verified(api, scope);
        return "Account #" + local.user + " · Device #" + local.device + "\n" + GroupCryptoService.fingerprint(local.pair.getPublic());
    }

    List<Map<String, Object>> envelopes(RemoteService api, Scope scope, Long groupId, Collection<Long> users,
                                        boolean includeSelf) throws IOException, GeneralSecurityException {
        Login local = verified(api, scope);
        Set<Long> recipients = new LinkedHashSet<>(users);
        if (includeSelf) recipients.add(local.user);
        Map<String, Object> payload = new HashMap<>();
        payload.put("userIds", List.copyOf(recipients));
        if (groupId != null) payload.put("groupId", groupId);
        var devices = list(api.request(scope, "DEVICE_LIST", payload), "devices");
        Set<Long> missing = new LinkedHashSet<>(recipients);
        for (Object value : devices) missing.remove(RemoteData.number(object(value), "userId"));
        if (!missing.isEmpty()) throw new RemoteException("NO_DEVICE", "Chưa có thiết bị đã xác minh cho tài khoản " + missing);

        SecretKey key = crypto.generateGroupKey();
        List<Map<String, Object>> envelopes = new ArrayList<>();
        Set<Long> deviceIds = new HashSet<>();
        for (Object value : devices) {
            var data = object(value);
            long recipient = RemoteData.number(data, "userId");
            long device = RemoteData.number(data, "deviceId");
            if (!recipients.contains(recipient) || !deviceIds.add(device)) throw new IOException("Invalid recipient list");
            PublicKey publicKey = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(RemoteData.bytes(data, "publicKey")));
            if (device == local.device) {
                if (recipient != local.user || !publicKey.equals(local.pair.getPublic())) throw new IOException("Local device key mismatch");
            } else {
                String fingerprint = GroupCryptoService.fingerprint(publicKey);
                if (!store.isTrusted(local.user, recipient, device, fingerprint)) {
                    if (!api.current(scope) || !confirm.confirm(recipient, device, fingerprint) || !api.current(scope)) {
                        throw new RemoteException("UNVERIFIED", "Chưa xác nhận dấu vân tay của thiết bị #" + device);
                    }
                    store.trust(local.user, recipient, device, fingerprint);
                }
            }
            envelopes.add(Map.of("deviceId", device, "wrappedKey", encode(crypto.wrapKey(key, publicKey))));
        }
        return envelopes;
    }

    int currentVersion(RemoteService api, Scope scope, long group) throws IOException, GeneralSecurityException {
        verified(api, scope);
        return Math.toIntExact(RemoteData.number(api.request(scope, "GROUP_KEY_VERSION", Map.of("groupId", group)), "keyVersion"));
    }

    private SecretKey key(RemoteService api, Scope scope, Login local, Version version)
            throws IOException, GeneralSecurityException {
        SecretKey cached = local.keys.get(version);
        if (cached != null) return cached;
        var envelope = api.request(scope, "GROUP_KEY_GET", Map.of("groupId", version.group(), "keyVersion", version.number()));
        if (RemoteData.number(envelope, "deviceId") != local.device) throw new InvalidKeyException("Wrong recipient");
        SecretKey key = crypto.unwrapKey(RemoteData.bytes(envelope, "wrappedKey"), local.pair.getPrivate());
        local.keys.put(version, key);
        return key;
    }

    Map<String, Object> encrypt(RemoteService api, Scope scope, long group, String text)
            throws IOException, GeneralSecurityException {
        Login local = verified(api, scope);
        int version = currentVersion(api, scope, group);
        var encrypted = crypto.encrypt(group, local.user, version, text, key(api, scope, local, new Version(group, version)));
        return Map.of("conversationId", group, "keyVersion", version, "nonce", encode(encrypted.nonce()),
                "ciphertext", encode(encrypted.ciphertext()));
    }

    Message decrypt(RemoteService api, Scope scope, Message message, Set<Integer> unavailableVersions) throws IOException {
        if (unavailableVersions.contains(message.getPayload().keyVersion())) return message;
        try {
            Login local = verified(api, scope);
            long group = message.getConversationId();
            var payload = message.getPayload();
            SecretKey key = key(api, scope, local, new Version(group, payload.keyVersion()));
            return message.decrypted(crypto.decrypt(group, message.getSenderId(), payload, key));
        } catch (RemoteException e) {
            if (!"FORBIDDEN".equals(e.getCode())) throw e;
            unavailableVersions.add(message.getPayload().keyVersion());
        } catch (GeneralSecurityException | IllegalArgumentException invalid) {
            // An unavailable key or damaged ciphertext affects only this message.
        }
        return message;
    }

    private static String encode(byte[] bytes) { return Base64.getEncoder().encodeToString(bytes); }
}
