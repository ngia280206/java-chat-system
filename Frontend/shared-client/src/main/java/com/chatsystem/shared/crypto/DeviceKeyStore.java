package com.chatsystem.shared.crypto;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.nio.channels.FileChannel;
import java.security.*;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.*;
import java.util.*;
import static java.nio.file.StandardOpenOption.*;

/** Each installation profile has a private directory, shared only by processes of the OS account. */
public final class DeviceKeyStore {
    private final Path profile;

    public DeviceKeyStore() {
        this(Path.of(System.getProperty("chat.deviceProfile",
                Path.of(System.getProperty("user.home"), ".java-chat-device").toString())));
    }

    public DeviceKeyStore(Path profile) { this.profile = profile.toAbsolutePath().normalize(); }

    private Path directory(long userId) throws IOException {
        if (userId <= 0) throw new IllegalArgumentException("Invalid account");
        Files.createDirectories(profile);
        Path dir = profile.resolve("account-" + userId);
        FileStore store = Files.getFileStore(profile);
        if (store.supportsFileAttributeView(PosixFileAttributeView.class)) {
            var perms = PosixFilePermissions.fromString("rwx------");
            Files.createDirectories(dir, PosixFilePermissions.asFileAttribute(perms));
            if (Files.isSymbolicLink(dir)) throw new IOException("Invalid device directory");
            Files.setPosixFilePermissions(dir, perms);
        } else if (store.supportsFileAttributeView(AclFileAttributeView.class)) {
            String name = System.getProperty("user.name");
            String domain = System.getenv("USERDOMAIN");
            if (domain != null && !domain.isBlank()) name = domain + "\\" + name;
            var owner = dir.getFileSystem().getUserPrincipalLookupService().lookupPrincipalByName(name);
            var entry = AclEntry.newBuilder().setType(AclEntryType.ALLOW).setPrincipal(owner)
                    .setPermissions(EnumSet.allOf(AclEntryPermission.class))
                    .setFlags(AclEntryFlag.FILE_INHERIT, AclEntryFlag.DIRECTORY_INHERIT).build();
            FileAttribute<List<AclEntry>> acl = new FileAttribute<>() {
                public String name() { return "acl:acl"; }
                public List<AclEntry> value() { return List.of(entry); }
            };
            Files.createDirectories(dir, acl);
            if (Files.isSymbolicLink(dir)) throw new IOException("Invalid device directory");
            Files.getFileAttributeView(dir, AclFileAttributeView.class).setAcl(List.of(entry));
        } else throw new IOException("Device storage requires owner-only permissions");
        return dir;
    }

    public KeyPair loadOrCreate(long userId) throws IOException, GeneralSecurityException {
        Path dir = directory(userId);
        // Serialize both threads and separate client processes using the same profile.
        synchronized (DeviceKeyStore.class) {
            try (var channel = FileChannel.open(dir.resolve("identity.lock"), CREATE, WRITE);
                 var lock = channel.lock()) {
                Path file = dir.resolve("identity.pk8");
                KeyFactory factory = KeyFactory.getInstance("RSA");
                if (Files.exists(file)) {
                    var key = (RSAPrivateCrtKey) factory.generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(file)));
                    return new KeyPair(factory.generatePublic(new RSAPublicKeySpec(key.getModulus(), key.getPublicExponent())), key);
                }
                KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
                generator.initialize(3072);
                KeyPair pair = generator.generateKeyPair();
                Path pending = Files.createTempFile(dir, "identity-", ".tmp");
                try {
                    Files.write(pending, pair.getPrivate().getEncoded());
                    Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE);
                } finally { Files.deleteIfExists(pending); }
                return pair;
            }
        }
    }

    public boolean isTrusted(long account, long recipient, long device, String fingerprint) throws IOException {
        Path pin = directory(account).resolve(recipient + "-" + device + ".sha256");
        return Files.exists(pin) && fingerprint.equals(Files.readString(pin));
    }

    public void trust(long account, long recipient, long device, String fingerprint) throws IOException {
        Path dir = directory(account);
        Path pending = Files.createTempFile(dir, "fingerprint-", ".tmp");
        try {
            Files.writeString(pending, fingerprint);
            Files.move(pending, dir.resolve(recipient + "-" + device + ".sha256"),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(pending); }
    }
}
