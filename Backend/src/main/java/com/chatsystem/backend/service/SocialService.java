package com.chatsystem.backend.service;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.chatsystem.backend.model.FriendRequestInfo;
import com.chatsystem.backend.model.UserAccount;
import com.chatsystem.backend.model.UserInfo;
import com.chatsystem.backend.repository.SocialRepository;

public class SocialService {
    private final SocialRepository repository;
    private final SessionService sessions;
    private final PresenceService presence;

    public SocialService(SocialRepository repository, SessionService sessions, PresenceService presence) {
        this.repository = repository;
        this.sessions = sessions;
        this.presence = presence;
    }

    public Map<String, Object> getState(String token) throws SQLException {
        UserAccount user = requireUser(token);
        long actorId = user.getId();

        List<UserInfo> friends = repository.findFriends(actorId);
        List<UserInfo> discoverableUsers = repository.findDiscoverableUsers(actorId);
        List<UserInfo> blockedUsers = repository.findBlockedUsers(actorId);
        List<UserInfo> requestParticipants = repository.findRequestParticipants(actorId);
        List<FriendRequestInfo> incomingRequests = repository.findIncomingRequests(actorId);
        List<FriendRequestInfo> outgoingRequests = repository.findOutgoingRequests(actorId);

        List<UserInfo> allUsers = new ArrayList<>(friends);
        allUsers.addAll(discoverableUsers);
        allUsers.addAll(blockedUsers);
        allUsers.addAll(requestParticipants);
        allUsers.add(UserInfo.from(user));

        // A user may appear in several lists. Keep one entry for each ID.
        Map<Long, UserInfo> usersById = new LinkedHashMap<>();
        for (UserInfo account : allUsers) {
            usersById.put(account.getId(), account);
        }

        List<Map<String, Object>> users = new ArrayList<>();
        for (UserInfo account : usersById.values()) {
            Map<String, Object> data = account.toMap();
            data.put("online", presence.isOnline(account.getId()));
            users.add(data);
        }

        Map<String, Object> state = new HashMap<>();
        state.put("users", users);
        state.put("friendIds", userIds(friends));
        state.put("discoverableIds", userIds(discoverableUsers));
        state.put("blockedIds", userIds(blockedUsers));
        state.put("incomingRequests", requestMaps(incomingRequests));
        state.put("outgoingRequests", requestMaps(outgoingRequests));
        return state;
    }

    public FriendRequestInfo sendRequest(String token, long targetId) throws SQLException {
        UserAccount user = requireUser(token);
        validateTarget(user.getId(), targetId);
        // Database constraints/triggers check blocking, existing friends and pending requests.
        return repository.sendRequest(user.getId(), targetId);
    }

    public void acceptRequest(String token, long requestId) throws SQLException {
        respondRequest(token, requestId, "ACCEPTED");
    }

    public void rejectRequest(String token, long requestId) throws SQLException {
        respondRequest(token, requestId, "REJECTED");
    }

    public void cancelRequest(String token, long requestId) throws SQLException {
        respondRequest(token, requestId, "CANCELLED");
    }

    public void removeFriend(String token, long targetId) throws SQLException {
        UserAccount user = requireUser(token);
        validateTarget(user.getId(), targetId);
        if (!repository.removeFriend(user.getId(), targetId)) {
            throw new IllegalArgumentException("These accounts are not friends.");
        }
    }

    public void blockUser(String token, long targetId) throws SQLException {
        UserAccount user = requireUser(token);
        validateTarget(user.getId(), targetId);
        repository.blockUser(user.getId(), targetId);
    }

    public void unblockUser(String token, long targetId) throws SQLException {
        UserAccount user = requireUser(token);
        validateTarget(user.getId(), targetId);
        repository.unblockUser(user.getId(), targetId);
    }

    private UserAccount requireUser(String token) throws SQLException {
        UserAccount user = sessions.requireUser(token);
        if (user == null) {
            throw new SecurityException("Invalid or expired session token.");
        }
        return user;
    }

    private void validateTarget(long actorId, long targetId) {
        if (targetId <= 0 || targetId == actorId) {
            throw new IllegalArgumentException("Choose another valid account.");
        }
    }

    private void respondRequest(String token, long requestId, String status) throws SQLException {
        UserAccount user = requireUser(token);
        if (requestId <= 0) {
            throw new IllegalArgumentException("Invalid friend request ID.");
        }
        // The SQL function checks who may accept, reject or cancel a pending request.
        repository.respondRequest(user.getId(), requestId, status);
    }

    private List<Long> userIds(List<UserInfo> users) {
        List<Long> ids = new ArrayList<>();
        for (UserInfo user : users) {
            ids.add(user.getId());
        }
        return ids;
    }

    private List<Map<String, Object>> requestMaps(List<FriendRequestInfo> requests) {
        List<Map<String, Object>> data = new ArrayList<>();
        for (FriendRequestInfo request : requests) {
            data.add(request.toMap());
        }
        return data;
    }
}
