package polaris.networking.gameserver.auth;

import static polaris.networking.gameserver.auth.AuthHttpUtil.EMAIL_RE;
import static polaris.networking.gameserver.auth.AuthHttpUtil.FIGURE_RE;
import static polaris.networking.gameserver.auth.AuthHttpUtil.USERNAME_RE;
import static polaris.networking.gameserver.auth.AuthHttpUtil.bannedPayload;
import static polaris.networking.gameserver.auth.AuthHttpUtil.checkPassword;
import static polaris.networking.gameserver.auth.AuthHttpUtil.errorPayload;
import static polaris.networking.gameserver.auth.AuthHttpUtil.lookupAccountBan;
import static polaris.networking.gameserver.auth.AuthHttpUtil.lookupIpBan;
import static polaris.networking.gameserver.auth.AuthHttpUtil.mintResetToken;
import static polaris.networking.gameserver.auth.AuthHttpUtil.mintSsoTicket;
import static polaris.networking.gameserver.auth.AuthHttpUtil.readBoolean;
import static polaris.networking.gameserver.auth.AuthHttpUtil.readInt;
import static polaris.networking.gameserver.auth.AuthHttpUtil.readString;
import static polaris.networking.gameserver.auth.AuthHttpUtil.sendJson;

import com.google.gson.JsonObject;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpResponseStatus;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.hotel.MaintenanceMode;
import polaris.hotel.users.firstlogin.FirstLoginSetupService;
import polaris.messages.outgoing.handshake.DisconnectReasonComposer;

final class SessionEndpoints {

    private static final Logger LOGGER = LoggerFactory.getLogger(SessionEndpoints.class);

    private SessionEndpoints() {}

    /** The remember cookie settings, read on every request so a change applies without a restart. */
    private static RememberCookie.Settings rememberCookies() {
        return RememberCookie.Settings.from(Emulator.getConfig());
    }

    static boolean submitResetEmail(Runnable task) {
        return AuthHttpHandler.submitTask(task);
    }

    static void handleLogout(ChannelHandlerContext ctx, FullHttpRequest req, JsonObject body) {
        String ssoTicket = readString(body, "ssoTicket");
        RememberCookie.Settings cookies = rememberCookies();
        String rememberToken = RememberCookie.token(req, body, cookies);
        String cookieToken = RememberCookie.fromCookie(req, cookies);
        JsonObject ok = new JsonObject();
        ok.addProperty("message", "Logged out.");

        try (Connection conn = Emulator.getDatabase().getDataSource().getConnection()) {
            int userId = 0;
            int rememberUserId = rememberToken.isEmpty() ? 0 : RememberJwtService.revokeFromToken(conn, rememberToken);
            // A body token and a cookie of another login on this browser: both end here.
            if (!cookieToken.isEmpty() && !cookieToken.equals(rememberToken)) {
                RememberJwtService.revokeFromToken(conn, cookieToken);
            }

            if (ssoTicket != null && !ssoTicket.isEmpty()) {
                try (PreparedStatement lookup = conn.prepareStatement(
                        "SELECT id FROM users WHERE auth_ticket = ? AND (auth_ticket_expires_at IS NULL OR auth_ticket_expires_at >= NOW()) LIMIT 1")) {
                    lookup.setString(1, ssoTicket);
                    try (ResultSet rs = lookup.executeQuery()) {
                        if (rs.next()) userId = rs.getInt("id");
                    }
                }
            }

            int bearerUserId = AccessTokenService.verify(conn, bearerToken(req));
            if (userId == 0) {
                userId = bearerUserId > 0 ? bearerUserId : rememberUserId;
            }

            if (userId > 0) {
                try (PreparedStatement clear = conn.prepareStatement(
                        "UPDATE users SET auth_ticket = '', auth_ticket_expires_at = NULL, online = '0' WHERE id = ? LIMIT 1")) {
                    clear.setInt(1, userId);
                    clear.executeUpdate();
                }

                AccessTokenService.revokeAll(conn, userId);

                if (Emulator.getGameServer() != null && Emulator.getGameServer().getGameClientManager() != null) {
                    polaris.hotel.users.User user =
                            Emulator.getGameServer().getGameClientManager().getUser(userId);
                    if (user != null && user.getClient() != null) {
                        Emulator.getGameServer()
                                .getGameClientManager()
                                .disconnectWithReason(user.getClient(), DisconnectReasonComposer.LOGOUT);
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.error("Logout cleanup failed", e);
        }

        sendJson(ctx, req, HttpResponseStatus.OK, ok, cookieToken.isEmpty() ? null : RememberCookie.expire(cookies));
    }

    /**
     * Puts the remember token in the reply, or, for a client in cookie mode, in an HttpOnly cookie it never sees.
     * Returns the Set-Cookie value, null when the token went into the reply.
     */
    static String addRemember(JsonObject reply, RememberJwtService.RotationResult remembered, boolean cookieMode) {
        if (!cookieMode) {
            reply.addProperty("rememberToken", remembered.jwt);
            return null;
        }
        reply.addProperty("rememberExpiresAt", remembered.expiresAt);
        return RememberCookie.issue(
                remembered.jwt, remembered.expiresAt, Instant.now().getEpochSecond(), rememberCookies());
    }

    /** A request whose body carries no token reads the cookie, and so is answered in cookie mode. */
    private static boolean inCookieMode(JsonObject body) {
        return RememberCookie.requested(body)
                || readString(body, "rememberToken").trim().isEmpty();
    }

    static void handleRemember(ChannelHandlerContext ctx, FullHttpRequest req, JsonObject body, String ip) {
        RememberCookie.Settings cookies = rememberCookies();
        boolean cookieMode = inCookieMode(body);
        String jwt = RememberCookie.token(req, body, cookies);
        if (jwt.isEmpty()) {
            sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, errorPayload("Missing rememberToken."));
            return;
        }

        try (Connection conn = Emulator.getDatabase().getDataSource().getConnection()) {
            int peekedUserId = RememberJwtService.peekUserId(jwt);
            if (peekedUserId > 0
                    && !passesMaintenanceGate(
                            ctx, req, lookupRank(conn, peekedUserId), "auth/remember", peekedUserId)) {
                return;
            }

            RememberJwtService.RotationResult rot = RememberJwtService.rotate(conn, jwt, ip);
            if (rot == null) {
                sendJson(
                        ctx,
                        req,
                        HttpResponseStatus.UNAUTHORIZED,
                        errorPayload("Remember token invalid or expired."),
                        cookieMode ? RememberCookie.expire(cookies) : null);
                return;
            }
            if (refuseBanned(ctx, req, conn, rot.userId, ip, rot.jwt)) {
                return;
            }

            String ssoTicket = mintSsoTicket();
            Timestamp ssoExpiry = newSsoTicketExpiry();
            try (PreparedStatement upd = conn.prepareStatement(
                    "UPDATE users SET auth_ticket = ?, auth_ticket_expires_at = ?, ip_current = ? WHERE id = ? LIMIT 1")) {
                upd.setString(1, ssoTicket);
                upd.setTimestamp(2, ssoExpiry);
                upd.setString(3, ip == null ? "" : ip);
                upd.setInt(4, rot.userId);
                upd.executeUpdate();
            }

            JsonObject ok = new JsonObject();
            ok.addProperty("ssoTicket", ssoTicket);
            ok.addProperty("ssoTicketExpiresAt", ssoExpiry.toInstant().getEpochSecond());
            ok.addProperty("username", rot.username);
            String setCookie = addRemember(ok, rot, cookieMode);
            ok.addProperty("expiresAt", rot.expiresAt);
            ok.addProperty("rememberExpiresAt", rot.expiresAt);
            AccessTokenService.Issued access = AccessTokenService.issue(conn, rot.userId);
            ok.addProperty("accessToken", access.token);
            ok.addProperty("accessTokenExpiresAt", access.expiresAt);
            sendJson(ctx, req, HttpResponseStatus.OK, ok, setCookie);
        } catch (Exception e) {
            LOGGER.error("Remember login failed", e);
            sendJson(ctx, req, HttpResponseStatus.INTERNAL_SERVER_ERROR, errorPayload("Server error."));
        }
    }

    static void handleSsoToken(ChannelHandlerContext ctx, FullHttpRequest req, JsonObject body, String ip) {
        String ssoTicket = readString(body, "ssoTicket").trim();
        if (ssoTicket.isEmpty() || ssoTicket.length() > 128) {
            AuthRateLimiter.recordFailure(ip);
            sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, errorPayload("Missing or invalid ssoTicket."));
            return;
        }

        try (Connection conn = openConnection();
                PreparedStatement lookup = conn.prepareStatement(
                        "SELECT id, username FROM users WHERE auth_ticket = ? AND (auth_ticket_expires_at IS NULL OR auth_ticket_expires_at >= NOW()) LIMIT 1")) {
            lookup.setString(1, ssoTicket);
            try (ResultSet rs = lookup.executeQuery()) {
                int userId = 0;
                String username = null;

                if (rs.next()) {
                    userId = rs.getInt("id");
                    username = rs.getString("username");
                } else {
                    polaris.hotel.gameclients.GameClient online = gameClients().findClientBySsoTicket(ssoTicket);
                    if (online != null && online.getUser() != null && online.claimSsoTicketExchange()) {
                        userId = online.getUser().getUserInfo().getId();
                        username = online.getUser().getUserInfo().getUsername();
                    }
                }

                if (userId <= 0 || username == null) {
                    AuthRateLimiter.recordFailure(ip);
                    sendJson(ctx, req, HttpResponseStatus.UNAUTHORIZED, errorPayload("SSO ticket not recognised."));
                    return;
                }

                if (refuseBanned(ctx, req, conn, userId, ip, null)) {
                    return;
                }

                if (!passesMaintenanceGate(ctx, req, lookupRank(conn, userId), "auth/sso-token", userId)) {
                    return;
                }

                AuthRateLimiter.recordSuccess(ip);

                AccessTokenService.Issued access = AccessTokenService.issue(conn, userId);
                JsonObject ok = new JsonObject();
                ok.addProperty("username", username);
                ok.addProperty("accessToken", access.token);
                ok.addProperty("accessTokenExpiresAt", access.expiresAt);
                sendJson(ctx, req, HttpResponseStatus.OK, ok);
            }
        } catch (Exception e) {
            LOGGER.error("[auth/sso-token] lookup failed", e);
            sendJson(ctx, req, HttpResponseStatus.INTERNAL_SERVER_ERROR, errorPayload("Server error."));
        }
    }

    /**
     * A fresh access token for the holder of a valid one while that user is in the hotel. Without "remember me" the
     * token was never renewed, so every HTTP feature stopped once it expired, until the next login. A ban or a
     * password change still ends it: {@link AccessTokenService#verify} refuses a revoked or rebound token.
     */
    static void handleTokenRenew(ChannelHandlerContext ctx, FullHttpRequest req, String ip) {
        try (Connection conn = openConnection()) {
            int userId = AccessTokenService.verify(conn, bearerToken(req));
            if (userId <= 0 || gameClients().getUser(userId) == null) {
                AuthRateLimiter.recordFailure(ip);
                sendJson(ctx, req, HttpResponseStatus.UNAUTHORIZED, errorPayload("Access token cannot be renewed."));
                return;
            }

            if (refuseBanned(ctx, req, conn, userId, ip, null)) {
                return;
            }

            AccessTokenService.Issued access = AccessTokenService.issue(conn, userId);
            JsonObject ok = new JsonObject();
            ok.addProperty("accessToken", access.token);
            ok.addProperty("accessTokenExpiresAt", access.expiresAt);
            sendJson(ctx, req, HttpResponseStatus.OK, ok);
        } catch (Exception e) {
            LOGGER.error("[auth/token/renew] failed", e);
            sendJson(ctx, req, HttpResponseStatus.INTERNAL_SERVER_ERROR, errorPayload("Server error."));
        }
    }

    private static Connection openConnection() throws SQLException {
        return Emulator.getDatabase().getDataSource().getConnection();
    }

    private static polaris.hotel.gameclients.GameClientManager gameClients() {
        return Emulator.getGameServer().getGameClientManager();
    }

    static void handleRefresh(ChannelHandlerContext ctx, FullHttpRequest req, JsonObject body, String ip) {
        RememberCookie.Settings cookies = rememberCookies();
        boolean cookieMode = inCookieMode(body);
        String jwt = RememberCookie.token(req, body, cookies);
        if (jwt.isEmpty()) {
            sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, errorPayload("Missing rememberToken."));
            return;
        }

        try (Connection conn = Emulator.getDatabase().getDataSource().getConnection()) {
            int peekedUserId = RememberJwtService.peekUserId(jwt);
            if (peekedUserId > 0
                    && !passesMaintenanceGate(ctx, req, lookupRank(conn, peekedUserId), "auth/refresh", peekedUserId)) {
                return;
            }

            RememberJwtService.RotationResult rot = RememberJwtService.rotate(conn, jwt, ip);
            if (rot == null) {
                sendJson(
                        ctx,
                        req,
                        HttpResponseStatus.UNAUTHORIZED,
                        errorPayload("Remember token invalid or expired."),
                        cookieMode ? RememberCookie.expire(cookies) : null);
                return;
            }
            if (refuseBanned(ctx, req, conn, rot.userId, ip, rot.jwt)) {
                return;
            }
            JsonObject ok = new JsonObject();
            String setCookie = addRemember(ok, rot, cookieMode);
            ok.addProperty("expiresAt", rot.expiresAt);
            ok.addProperty("rememberExpiresAt", rot.expiresAt);
            AccessTokenService.Issued access = AccessTokenService.issue(conn, rot.userId);
            ok.addProperty("accessToken", access.token);
            ok.addProperty("accessTokenExpiresAt", access.expiresAt);
            sendJson(ctx, req, HttpResponseStatus.OK, ok, setCookie);
        } catch (Exception e) {
            LOGGER.error("Refresh failed", e);
            sendJson(ctx, req, HttpResponseStatus.INTERNAL_SERVER_ERROR, errorPayload("Server error."));
        }
    }

    /**
     * Refuses a session to a banned account or address, as the password login does, and ends what the
     * user still holds: the remember family the token belongs to and every access token. A remember
     * token used to go on minting tickets and access tokens for its thirty days after a ban.
     */
    static boolean refuseBanned(
            ChannelHandlerContext ctx, FullHttpRequest req, Connection conn, int userId, String ip, String rememberJwt)
            throws SQLException {
        AuthHttpUtil.BanInfo ban = lookupAccountBan(conn, userId);
        if (ban == null && ip != null && !ip.isEmpty()) {
            ban = lookupIpBan(conn, ip);
        }
        if (ban == null) {
            return false;
        }

        LOGGER.info("[auth/session] ban hit userId={} type={} expires={}", userId, ban.type, ban.expiresAt);
        if (rememberJwt != null) {
            RememberJwtService.revokeFromToken(conn, rememberJwt);
        }
        AccessTokenService.revokeAll(conn, userId);
        sendJson(ctx, req, HttpResponseStatus.FORBIDDEN, bannedPayload(ban));
        return true;
    }

    /** The reset link's token is unknown, used or expired: the code tells the client to drop it and ask for a new mail. */
    static JsonObject invalidResetLinkPayload() {
        JsonObject obj = errorPayload("This reset link is invalid or has expired. Request a new one.");
        obj.addProperty("code", "reset_link_invalid");
        return obj;
    }

    private static JsonObject maintenancePayload() {
        JsonObject obj = errorPayload(MaintenanceMode.getMessage());
        obj.addProperty("maintenance", true);
        obj.addProperty("code", "maintenance");
        return obj;
    }

    private static int lookupRank(Connection conn, int userId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("SELECT `rank` FROM users WHERE id = ? LIMIT 1")) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt("rank") : Integer.MIN_VALUE;
            }
        }
    }

    private static boolean passesMaintenanceGate(
            ChannelHandlerContext ctx, FullHttpRequest req, int rankId, String route, int userId) {
        if (MaintenanceMode.canLogin(rankId)) return true;
        LOGGER.info(
                "[{}] refused by maintenance mode userId={} rank={} minRank={}",
                route,
                userId,
                rankId,
                MaintenanceMode.getMinRank());
        sendJson(ctx, req, HttpResponseStatus.SERVICE_UNAVAILABLE, maintenancePayload());
        return false;
    }

    /**
     * The Habbo name as it is stored for a login typed in any case. A hotel whose users.username has a binary (_bin)
     * collation matched "duckietm" only to a user named exactly that, so DuckieTM could not log in with it. An exact
     * match is used as it is; otherwise a single case-insensitive match is. Two names that differ only in case are
     * left to the exact match, so neither account can be reached through the other's spelling.
     */
    static String loginName(Connection conn, String typed) throws SQLException {
        try (PreparedStatement exact = conn.prepareStatement("SELECT 1 FROM users WHERE username = ? LIMIT 1")) {
            exact.setString(1, typed);
            try (ResultSet rs = exact.executeQuery()) {
                if (rs.next()) return typed;
            }
        }
        try (PreparedStatement anyCase =
                conn.prepareStatement("SELECT username FROM users WHERE LOWER(username) = LOWER(?) LIMIT 2")) {
            anyCase.setString(1, typed);
            try (ResultSet rs = anyCase.executeQuery()) {
                if (!rs.next()) return typed;
                String stored = rs.getString("username");
                return rs.next() || stored == null ? typed : stored;
            }
        }
    }

    static void handleLogin(ChannelHandlerContext ctx, FullHttpRequest req, JsonObject body, String ip) {
        String username = readString(body, "username").trim();
        String password = readString(body, "password");
        boolean rememberMe = readBoolean(body, "remember", false) || readBoolean(body, "rememberMe", false);

        if (username.isEmpty() || password.isEmpty()) {
            sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, errorPayload("Missing credentials."));
            return;
        }

        // The per-IP throttle alone is cleared by any successful login, so the
        // account being guessed carries its own counter and backoff.
        if (AuthRateLimiter.isAccountLocked(username, ip)) {
            long secs = AuthRateLimiter.secondsUntilAccountUnlock(username, ip);
            LOGGER.info(
                    "[auth/login] account throttled username='{}' ip={} for {}s",
                    AuthHttpUtil.forLog(username),
                    ip,
                    secs);
            sendJson(
                    ctx,
                    req,
                    HttpResponseStatus.TOO_MANY_REQUESTS,
                    errorPayload("Too many attempts. Try again in " + secs + "s."));
            return;
        }

        try (Connection conn = Emulator.getDatabase().getDataSource().getConnection()) {
            if (ip != null && !ip.isEmpty()) {
                AuthHttpUtil.BanInfo ipBan = lookupIpBan(conn, ip);
                if (ipBan != null) {
                    LOGGER.info("[auth/login] ip ban hit ip={} type={} expires={}", ip, ipBan.type, ipBan.expiresAt);
                    sendJson(ctx, req, HttpResponseStatus.FORBIDDEN, bannedPayload(ipBan));
                    return;
                }
            }

            try (PreparedStatement stmt = conn.prepareStatement(
                    "SELECT id, username, password, `rank` FROM users WHERE username = ? LIMIT 1")) {
                stmt.setString(1, loginName(conn, username));
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) {
                        LOGGER.info(
                                "[auth/login] user not found username='{}' ip={}", AuthHttpUtil.forLog(username), ip);
                        AuthRateLimiter.recordFailure(ip);
                        AuthRateLimiter.recordAccountFailure(username, ip);
                        sendJson(
                                ctx,
                                req,
                                HttpResponseStatus.UNAUTHORIZED,
                                errorPayload("Invalid Habbo name or password."));
                        return;
                    }

                    int userId = rs.getInt("id");
                    String stored = rs.getString("password");
                    // Only the kind of value stored is logged: a hotel imported with plain or legacy passwords would
                    // otherwise write the start of a real password to the log on every failed attempt.
                    String storedPreview = stored == null
                            ? "<null>"
                            : (stored.isEmpty() ? "<empty>" : (stored.startsWith("$2") ? "bcrypt" : "not bcrypt"));

                    if (stored == null || stored.isEmpty() || !checkPassword(password, stored)) {
                        LOGGER.info(
                                "[auth/login] password mismatch for user id={} username='{}' stored='{}'",
                                userId,
                                AuthHttpUtil.forLog(username),
                                storedPreview);
                        AuthRateLimiter.recordFailure(ip);
                        AuthRateLimiter.recordAccountFailure(username, ip);
                        sendJson(
                                ctx,
                                req,
                                HttpResponseStatus.UNAUTHORIZED,
                                errorPayload("Invalid Habbo name or password."));
                        return;
                    }

                    AuthHttpUtil.BanInfo accountBan = lookupAccountBan(conn, userId);
                    if (accountBan != null) {
                        LOGGER.info(
                                "[auth/login] account ban hit userId={} type={} expires={}",
                                userId,
                                accountBan.type,
                                accountBan.expiresAt);
                        AuthRateLimiter.recordSuccess(ip, username);
                        sendJson(ctx, req, HttpResponseStatus.FORBIDDEN, bannedPayload(accountBan));
                        return;
                    }

                    if (!passesMaintenanceGate(ctx, req, rs.getInt("rank"), "auth/login", userId)) {
                        AuthRateLimiter.recordSuccess(ip, username);
                        return;
                    }

                    String ssoTicket = mintSsoTicket();
                    Timestamp ssoExpiry = newSsoTicketExpiry();

                    try (PreparedStatement upd = conn.prepareStatement(
                            "UPDATE users SET auth_ticket = ?, auth_ticket_expires_at = ?, ip_current = ? WHERE id = ? LIMIT 1")) {
                        upd.setString(1, ssoTicket);
                        upd.setTimestamp(2, ssoExpiry);
                        upd.setString(3, ip == null ? "" : ip);
                        upd.setInt(4, userId);
                        upd.executeUpdate();
                    }

                    RememberJwtService.RotationResult remembered = null;
                    if (rememberMe) {
                        try {
                            remembered =
                                    RememberJwtService.issueForNewFamily(conn, userId, rs.getString("username"), ip);
                        } catch (SQLException e) {
                            LOGGER.error("Failed to issue remember-me JWT for userId=" + userId, e);
                        }
                    }

                    AuthRateLimiter.recordSuccess(ip, username);

                    JsonObject ok = new JsonObject();
                    ok.addProperty("ssoTicket", ssoTicket);
                    ok.addProperty("ssoTicketExpiresAt", ssoExpiry.toInstant().getEpochSecond());
                    ok.addProperty("username", rs.getString("username"));
                    String setCookie =
                            remembered == null ? null : addRemember(ok, remembered, RememberCookie.requested(body));
                    AccessTokenService.Issued access = AccessTokenService.issue(conn, userId);
                    ok.addProperty("accessToken", access.token);
                    ok.addProperty("accessTokenExpiresAt", access.expiresAt);
                    sendJson(ctx, req, HttpResponseStatus.OK, ok, setCookie);
                }
            }
        } catch (Exception e) {
            LOGGER.error("Login query failed for username=" + AuthHttpUtil.forLog(username), e);
            sendJson(ctx, req, HttpResponseStatus.INTERNAL_SERVER_ERROR, errorPayload("Server error."));
        }
    }

    /**
     * Two registrations from one IP checked the quota at the same time and both went in. Registrations sharing a
     * stripe run one at a time from the quota check to the commit.
     */
    private static final Object[] REGISTRATION_LOCKS = new Object[64];

    static {
        for (int i = 0; i < REGISTRATION_LOCKS.length; i++) {
            REGISTRATION_LOCKS[i] = new Object();
        }
    }

    static Object registrationLock(String ip) {
        int hash = ip == null ? 0 : ip.hashCode();
        return REGISTRATION_LOCKS[Math.floorMod(hash, REGISTRATION_LOCKS.length)];
    }

    /**
     * The e-mail column has no unique index, so two registrations with the same address from two IPs both passed the
     * check. Registrations sharing an address stripe also run one at a time; this lock is always taken after the IP
     * one, so the two can never wait on each other.
     */
    private static final Object[] REGISTRATION_EMAIL_LOCKS = new Object[64];

    static {
        for (int i = 0; i < REGISTRATION_EMAIL_LOCKS.length; i++) {
            REGISTRATION_EMAIL_LOCKS[i] = new Object();
        }
    }

    static Object registrationEmailLock(String email) {
        int hash = email == null ? 0 : email.toLowerCase(Locale.ROOT).hashCode();
        return REGISTRATION_EMAIL_LOCKS[Math.floorMod(hash, REGISTRATION_EMAIL_LOCKS.length)];
    }

    static void handleRegister(ChannelHandlerContext ctx, FullHttpRequest req, JsonObject body, String ip) {
        ConfigurationManager config = Emulator.getConfig();
        if (!config.getBoolean("login.register.enabled", true)) {
            sendJson(ctx, req, HttpResponseStatus.FORBIDDEN, errorPayload("Registration is closed."));
            return;
        }

        String username = readString(body, "username").trim();
        String email = readString(body, "email").trim();
        String password = readString(body, "password");
        String figure = readString(body, "figure").trim();
        String gender = readString(body, "gender").trim().toUpperCase();
        int templateId = readInt(body, "templateId", 0);

        if (!USERNAME_RE.matcher(username).matches()) {
            sendJson(
                    ctx,
                    req,
                    HttpResponseStatus.BAD_REQUEST,
                    errorPayload("Username must be 3-32 chars (letters, numbers, . _ -)."));
            return;
        }
        if (!EMAIL_RE.matcher(email).matches()) {
            sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, errorPayload("Invalid email address."));
            return;
        }
        if (password.length() < 8) {
            sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, errorPayload("Password must be at least 8 characters."));
            return;
        }

        synchronized (registrationLock(ip)) {
            synchronized (registrationEmailLock(email)) {
                register(ctx, req, config, ip, username, email, password, figure, gender, templateId);
            }
        }
    }

    private static void register(
            ChannelHandlerContext ctx,
            FullHttpRequest req,
            ConfigurationManager config,
            String ip,
            String username,
            String email,
            String password,
            String figure,
            String gender,
            int templateId) {
        try (Connection conn = Emulator.getDatabase().getDataSource().getConnection()) {
            // The account, its currencies and its template room are written together or not at all.
            conn.setAutoCommit(false);
            boolean created;
            try {
                created = registerInTransaction(
                        ctx, req, conn, config, ip, username, email, password, figure, gender, templateId);
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            }

            if (!created) {
                return;
            }

            AvailabilityCache.invalidateEmail(email);
            AvailabilityCache.invalidateUsername(username);

            JsonObject ok = new JsonObject();
            ok.addProperty(
                    "message",
                    "Welcome aboard, " + username
                            + "! Your account is ready — log in below with the password you just chose.");
            sendJson(ctx, req, HttpResponseStatus.OK, ok);
        } catch (Exception e) {
            LOGGER.error("Register query failed for username=" + AuthHttpUtil.forLog(username), e);
            sendJson(ctx, req, HttpResponseStatus.INTERNAL_SERVER_ERROR, errorPayload("Server error."));
        }
    }

    /** @return whether the account was created; false when a response explaining why not was already sent. */
    private static boolean registerInTransaction(
            ChannelHandlerContext ctx,
            FullHttpRequest req,
            Connection conn,
            ConfigurationManager config,
            String ip,
            String username,
            String email,
            String password,
            String figure,
            String gender,
            int templateId)
            throws Exception {
        // The same list a rename is checked against: a reserved or forbidden name could be taken by registering it.
        if (AccountChangeEndpoints.isUsernameBanned(conn, username)) {
            sendJson(ctx, req, HttpResponseStatus.CONFLICT, errorPayload("That username is not allowed."));
            return false;
        }

        int maxPerIp = config.getInt("register.max_per_ip", 5);
        // The database quota below compares ip_register as text, so every address of an IPv6 /64 had its own
        // quota: accounts made in the last day are also counted per client bucket.
        if (!AuthRateLimiter.registrationAllowed(ip, maxPerIp)) {
            sendJson(
                    ctx,
                    req,
                    HttpResponseStatus.TOO_MANY_REQUESTS,
                    errorPayload("This IP has reached the maximum of " + maxPerIp + " registered accounts."));
            return false;
        }
        if (maxPerIp > 0 && ip != null && !ip.isEmpty()) {
            try (PreparedStatement quota = conn.prepareStatement("SELECT COUNT(*) FROM users WHERE ip_register = ?")) {
                quota.setString(1, ip);
                try (ResultSet rs = quota.executeQuery()) {
                    if (rs.next() && rs.getInt(1) >= maxPerIp) {
                        sendJson(
                                ctx,
                                req,
                                HttpResponseStatus.TOO_MANY_REQUESTS,
                                errorPayload(
                                        "This IP has reached the maximum of " + maxPerIp + " registered accounts."));
                        return false;
                    }
                }
            }
        }

        try (PreparedStatement check = conn.prepareStatement(
                "SELECT username, mail FROM users WHERE username = ? OR mail = ? OR LOWER(username) = LOWER(?) LIMIT 1")) {
            // LOWER keeps a name that differs only in case taken on a hotel whose username collation is binary.
            check.setString(1, username);
            check.setString(2, email);
            check.setString(3, username);
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next()) {
                    String existingUser = rs.getString("username");
                    String existingMail = rs.getString("mail");
                    boolean userTaken = existingUser != null && existingUser.equalsIgnoreCase(username);
                    boolean mailTaken = existingMail != null && existingMail.equalsIgnoreCase(email);
                    String message;
                    if (userTaken && mailTaken) message = "That Habbo name and email are already in use.";
                    else if (userTaken) message = "That Habbo name is already in use.";
                    else message = "That email address is already in use.";
                    sendJson(ctx, req, HttpResponseStatus.CONFLICT, errorPayload(message));
                    return false;
                }
            }
        }

        String hashed = PasswordHasher.hash(password, 12);
        String defaultLook =
                config.getValue("register.default.look", "hr-100-7.hd-180-1.ch-210-66.lg-270-82.sh-290-80");
        String defaultMotto = config.getValue("register.default.motto", "I love Habbo!");
        int now = Emulator.getIntUnixTimestamp();

        String finalLook = (figure.isEmpty() || !FIGURE_RE.matcher(figure).matches()) ? defaultLook : figure;
        String finalGender = (gender.equals("M") || gender.equals("F")) ? gender : "M";

        int startingCredits = Math.max(0, config.getInt("new_user_credits", 0));
        int startingDuckets = Math.max(0, config.getInt("new_user_duckets", 0));
        int startingDiamonds = Math.max(0, config.getInt("new_user_diamonds", 0));

        int newUserId = 0;
        try (PreparedStatement ins = conn.prepareStatement(
                "INSERT INTO users (username, password, mail, account_created, "
                        + "ip_register, ip_current, last_online, last_login, motto, look, gender, "
                        + "credits, `rank`, home_room, machine_id, auth_ticket, online) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, 0, '', '', '0')",
                Statement.RETURN_GENERATED_KEYS)) {
            ins.setString(1, username);
            ins.setString(2, hashed);
            ins.setString(3, email);
            ins.setInt(4, now);
            ins.setString(5, ip == null ? "" : ip);
            ins.setString(6, ip == null ? "" : ip);
            ins.setInt(7, now);
            ins.setInt(8, now);
            ins.setString(9, defaultMotto);
            ins.setString(10, finalLook);
            ins.setString(11, finalGender);
            ins.setInt(12, startingCredits);
            ins.executeUpdate();
            try (ResultSet keys = ins.getGeneratedKeys()) {
                if (keys.next()) newUserId = keys.getInt(1);
            }
        }

        if (newUserId > 0 && (startingDuckets > 0 || startingDiamonds > 0)) {
            RegistrationSupport.seedUserCurrencies(conn, newUserId, startingDuckets, startingDiamonds);
        }

        LOGGER.info(
                "[auth/register] user created id={} username='{}' templateId={} credits={} duckets={} diamonds={}",
                newUserId,
                username,
                templateId,
                startingCredits,
                startingDuckets,
                startingDiamonds);

        // This account chose its look and room here, so the client's first-login setup is not offered to it.
        if (newUserId > 0) {
            try (PreparedStatement mark = conn.prepareStatement(FirstLoginSetupService.MARK_REGISTERED_SQL)) {
                mark.setInt(1, newUserId);
                mark.executeUpdate();
            } catch (SQLException e) {
                LOGGER.error("[auth/register] first-login setup mark failed userId=" + newUserId, e);
            }
        }

        if (newUserId > 0 && templateId > 0) {
            RegistrationSupport.cloneTemplateForUser(conn, templateId, newUserId, username);
        } else if (templateId > 0) {
            LOGGER.warn(
                    "[auth/register] skipping template clone: user insert did not return an id (username='{}')",
                    username);
        }

        AuthRateLimiter.recordRegistration(ip);
        return true;
    }

    /** The least time between two reset mails for the same account. */
    static final long RESET_RESEND_SECONDS = 120L;

    static final long RESET_TOKEN_LIFETIME_SECONDS = 60L * 60L;

    /**
     * Whether a reset mail went out for this account so recently that another would only flood the
     * inbox. A token lives an hour from when it was sent, so its expiry says when that was.
     */
    static boolean resetSentRecently(Timestamp expiresAt, long now) {
        if (expiresAt == null) return false;

        long sentAt = expiresAt.toInstant().getEpochSecond() - RESET_TOKEN_LIFETIME_SECONDS;
        return now - sentAt < RESET_RESEND_SECONDS;
    }

    static void handleForgot(ChannelHandlerContext ctx, FullHttpRequest req, JsonObject body, String ip) {
        // Unlimited, this mailed any address as often as asked and kept replacing the account's token.
        if (!AuthRateLimiter.tryProbe(ip)) {
            long secs = AuthRateLimiter.secondsUntilProbeReset(ip);
            sendJson(
                    ctx,
                    req,
                    HttpResponseStatus.TOO_MANY_REQUESTS,
                    errorPayload("Too many requests. Try again in " + secs + "s."));
            return;
        }

        String email = readString(body, "email").trim();

        if (!EMAIL_RE.matcher(email).matches()) {
            sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, errorPayload("Invalid email address."));
            return;
        }

        JsonObject ok = new JsonObject();
        ok.addProperty(
                "message",
                "Email sent! If an account matches that address you'll find a reset link in your inbox shortly (check spam if it doesn't show up within a minute).");

        try (Connection conn = resetConnection();
                PreparedStatement stmt =
                        conn.prepareStatement("SELECT id, username FROM users WHERE mail = ? LIMIT 1")) {
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    int userId = rs.getInt("id");
                    String username = rs.getString("username");
                    long now = Instant.now().getEpochSecond();

                    // One mail per account every two minutes, whatever the address asking: the same
                    // answer goes back either way, so nothing tells whether the address has an account.
                    try (PreparedStatement last =
                            conn.prepareStatement("SELECT expires_at FROM password_resets WHERE user_id = ? LIMIT 1")) {
                        last.setInt(1, userId);
                        try (ResultSet previous = last.executeQuery()) {
                            if (previous.next() && resetSentRecently(previous.getTimestamp("expires_at"), now)) {
                                sendJson(ctx, req, HttpResponseStatus.OK, ok);
                                return;
                            }
                        }
                    }

                    String token = mintResetToken();
                    long expiresAt = now + RESET_TOKEN_LIFETIME_SECONDS;

                    try (PreparedStatement ins = conn.prepareStatement(
                            "INSERT INTO password_resets (user_id, token, expires_at, created_ip) "
                                    + "VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE "
                                    + "token = VALUES(token), expires_at = VALUES(expires_at), created_ip = VALUES(created_ip)")) {
                        ins.setInt(1, userId);
                        ins.setString(2, token);
                        ins.setTimestamp(3, Timestamp.from(Instant.ofEpochSecond(expiresAt)));
                        ins.setString(4, ip == null ? "" : ip);
                        ins.executeUpdate();
                    }

                    String fullUrl = resetLink(
                            Emulator.getConfig().getValue("password.reset.url", ""),
                            CorsOriginGate.linkableOrigin(req),
                            token);
                    if (fullUrl.startsWith(RESET_URL_FALLBACK)) {
                        LOGGER.warn("[auth/forgot] no password.reset.url is set and the request's origin cannot be"
                                + " used: the reset link points at localhost. Set password.reset.url, for example"
                                + " https://your-hotel/?reset_token=%token%");
                    }
                    String subject = "Reset your Habbo password";
                    String message = "Hi " + username + ",\n\n"
                            + "Someone (hopefully you) requested a password reset for your Habbo account.\n"
                            + "Click the link below within the next hour to choose a new password:\n\n"
                            + fullUrl
                            + "\n\n" + "If you didn't request this you can safely ignore this email.";

                    if (!submitResetEmail(() -> SmtpMailService.send(email, subject, message))) {
                        LOGGER.warn("Reset email queue is full; " + "dropping delivery task");
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.error("Forgot-password query failed for email=" + email, e);
        }

        sendJson(ctx, req, HttpResponseStatus.OK, ok);
    }

    /** What a reset link starts with when nothing says where the client lives. */
    static final String RESET_URL_FALLBACK = "http://localhost/";

    /** The address a hotel had before it could be left unset; it is treated as unset. */
    private static final String RESET_URL_OLD_DEFAULT = "http://localhost/reset-password";

    /**
     * The link mailed for a password reset.
     *
     * <ul>
     *   <li>{@code password.reset.url} with {@code %token%} in it: the token goes there, for example
     *       {@code https://hotel/?reset_token=%token%} (the client's own reset window).
     *   <li>{@code password.reset.url} without it: the token is appended as {@code token=}, as a CMS page
     *       expects and as it always was.
     *   <li>Not set: the client the request came from, when its origin can be trusted, with
     *       {@code ?reset_token=}; otherwise localhost.
     * </ul>
     */
    static String resetLink(String configured, String trustedOrigin, String token) {
        String base = configured == null ? "" : configured.trim();
        if (base.equals(RESET_URL_OLD_DEFAULT)) base = "";

        if (!base.isEmpty()) {
            if (base.contains("%token%")) return base.replace("%token%", token);
            return base + (base.contains("?") ? "&" : "?") + "token=" + token;
        }

        String origin = trustedOrigin == null || trustedOrigin.isBlank() ? RESET_URL_FALLBACK : trustedOrigin + "/";
        return origin + "?reset_token=" + token;
    }

    /** What a reset token looks like: the URL-safe alphabet {@link #mintResetToken} writes. */
    private static final java.util.regex.Pattern RESET_TOKEN_RE =
            java.util.regex.Pattern.compile("^[A-Za-z0-9_-]{16,128}$");

    static boolean isResetTokenShape(String token) {
        return token != null && RESET_TOKEN_RE.matcher(token).matches();
    }

    /**
     * Finishes a password reset: the token from the mail and the new password. The mail was the only place the
     * token was shown, so holding it stands in for the old password. It works once and for an hour; a new
     * password signs every other session out, as changing the password does.
     */
    static void handleResetPassword(ChannelHandlerContext ctx, FullHttpRequest req, JsonObject body, String ip) {
        // Guessing tokens from one address is cut short the way probing for accounts is.
        if (!AuthRateLimiter.tryProbe(ip)) {
            long secs = AuthRateLimiter.secondsUntilProbeReset(ip);
            sendJson(
                    ctx,
                    req,
                    HttpResponseStatus.TOO_MANY_REQUESTS,
                    errorPayload("Too many requests. Try again in " + secs + "s."));
            return;
        }

        String token = readString(body, "token").trim();
        String newPassword = readString(body, "newPassword");
        String confirmPassword = readString(body, "confirmPassword");

        if (!isResetTokenShape(token)) {
            sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, invalidResetLinkPayload());
            return;
        }
        if (newPassword.isEmpty() || confirmPassword.isEmpty()) {
            sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, errorPayload("All fields are required."));
            return;
        }
        if (newPassword.length() > 256) {
            sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, errorPayload("Password too long."));
            return;
        }
        if (!newPassword.equals(confirmPassword)) {
            sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, errorPayload("New passwords do not match."));
            return;
        }
        if (newPassword.length() < 8) {
            sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, errorPayload("Password must be at least 8 characters."));
            return;
        }

        try (Connection conn = resetConnection()) {
            int userId = 0;
            Timestamp expiresAt = null;
            try (PreparedStatement lookup =
                    conn.prepareStatement("SELECT user_id, expires_at FROM password_resets WHERE token = ? LIMIT 1")) {
                lookup.setString(1, token);
                try (ResultSet rs = lookup.executeQuery()) {
                    if (rs.next()) {
                        userId = rs.getInt("user_id");
                        expiresAt = rs.getTimestamp("expires_at");
                    }
                }
            }

            if (userId <= 0 || resetTokenExpired(expiresAt, Instant.now().getEpochSecond())) {
                AuthRateLimiter.recordFailure(ip);
                sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, invalidResetLinkPayload());
                return;
            }

            String hashed = PasswordHasher.hash(newPassword, 12);
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                // The token goes first and decides: of two requests with the same token only one deletes a row.
                int used;
                try (PreparedStatement use =
                        conn.prepareStatement("DELETE FROM password_resets WHERE user_id = ? AND token = ?")) {
                    use.setInt(1, userId);
                    use.setString(2, token);
                    used = use.executeUpdate();
                }
                if (used != 1) {
                    conn.rollback();
                    sendJson(ctx, req, HttpResponseStatus.BAD_REQUEST, invalidResetLinkPayload());
                    return;
                }
                try (PreparedStatement upd = conn.prepareStatement("UPDATE users SET password = ?, auth_ticket = '', "
                        + "access_token_version = access_token_version + 1 "
                        + "WHERE id = ? LIMIT 1")) {
                    upd.setString(1, hashed);
                    upd.setInt(2, userId);
                    upd.executeUpdate();
                }
                RememberJwtService.revokeAllForUser(conn, userId);
                conn.commit();
            } catch (SQLException | RuntimeException transactionError) {
                try {
                    conn.rollback();
                } catch (SQLException _) {
                }
                throw transactionError;
            } finally {
                conn.setAutoCommit(previousAutoCommit);
            }

            LOGGER.info("[auth/reset-password] password reset for user id={} ip='{}'", userId, ip);

            JsonObject ok = new JsonObject();
            ok.addProperty("message", "Your password has been changed. You can now log in with it.");
            sendJson(ctx, req, HttpResponseStatus.OK, ok);
        } catch (Exception e) {
            LOGGER.error("[auth/reset-password] failed", e);
            sendJson(ctx, req, HttpResponseStatus.INTERNAL_SERVER_ERROR, errorPayload("Server error."));
        }
    }

    /** The connection both halves of a reset work on: asking for the mail and using its token. */
    private static Connection resetConnection() throws SQLException {
        return Emulator.getDatabase().getDataSource().getConnection();
    }

    /** A token is good until its expiry; one without an expiry is not good at all. */
    static boolean resetTokenExpired(Timestamp expiresAt, long now) {
        return expiresAt == null || expiresAt.toInstant().getEpochSecond() <= now;
    }

    private static String bearerToken(FullHttpRequest req) {
        String authorization = req.headers().get(HttpHeaderNames.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return "";
        }

        return authorization.substring(7).trim();
    }

    private static Timestamp newSsoTicketExpiry() {
        // Floor the TTL well above realistic handshake latency and app/DB clock
        // skew so a misconfigured tiny value cannot expire tickets before the
        // client can present them.
        int ttlSeconds = Math.max(15, Emulator.getConfig().getInt("login.sso.ticket.ttl.seconds", 60));
        return Timestamp.from(Instant.now().plusSeconds(ttlSeconds));
    }
}
