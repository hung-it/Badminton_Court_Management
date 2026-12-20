package com.bcm.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Lớp tiện ích xử lý JWT.
 * - Sinh access token và refresh token.
 * - Xác minh token.
 * - Trích xuất các claim từ token.
 */
@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.access-token-expiration}")
    private Long accessTokenExpiration;

    @Value("${jwt.refresh-token-expiration}")
    private Long refreshTokenExpiration;

    public static final String CLAIM_TOKEN_TYPE = "typ";
    public static final String TOKEN_TYPE_ACCESS = "ACCESS";
    public static final String TOKEN_TYPE_REFRESH = "REFRESH";
    public static final String CLAIM_USER_ID = "uid";
    public static final String CLAIM_ROLES = "roles";
    public static final String CLAIM_TOKEN_VERSION = "ver";

    /**
     * Sinh access token cho người dùng đã xác thực với các claim typ, uid và roles.
     * @param userDetails UserDetails của Spring Security
     * @return Access token dạng JWT
     */
    public String generateAccessToken(UserDetails userDetails) {
        Map<String, Object> claims = new HashMap<>();
        claims.put(CLAIM_TOKEN_TYPE, TOKEN_TYPE_ACCESS);

        if (userDetails instanceof com.bcm.security.UserPrincipal principal) {
            claims.put(CLAIM_USER_ID, principal.getId());
            claims.put(CLAIM_TOKEN_VERSION, principal.getTokenVersion());
            java.util.List<String> roles = principal.getAuthorities().stream()
                    .map(org.springframework.security.core.GrantedAuthority::getAuthority)
                    .toList();
            claims.put(CLAIM_ROLES, roles);
        } else if (userDetails != null && userDetails.getAuthorities() != null) {
            java.util.List<String> roles = userDetails.getAuthorities().stream()
                    .map(org.springframework.security.core.GrantedAuthority::getAuthority)
                    .toList();
            claims.put(CLAIM_ROLES, roles);
        }

        return createToken(claims, userDetails.getUsername(), accessTokenExpiration);
    }

    /**
     * Phát hành refresh token cho đúng danh tính nhằm cấp lại access token khi hết hạn.
     */
    public String generateRefreshToken(com.bcm.security.UserPrincipal principal) {
        Map<String, Object> claims = new HashMap<>();
        claims.put(CLAIM_TOKEN_TYPE, TOKEN_TYPE_REFRESH);
        claims.put(CLAIM_USER_ID, principal.getId());
        claims.put(CLAIM_TOKEN_VERSION, principal.getTokenVersion());
        return createToken(claims, principal.getUsername(), refreshTokenExpiration);
    }

    /**
     * Tạo JWT với các claim và subject.
     */
    private String createToken(Map<String, Object> claims, String subject, Long expiration) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(getSignKey())
                .compact();
    }

    /**
     * Tạo khóa ký từ khóa bí mật.
     */
    private SecretKey getSignKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secret);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * Trích xuất email trong subject của token.
     * @param token Token JWT
     * @return Email
     */
    public String extractEmail(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    /**
     * Trích xuất thời điểm hết hạn của token.
     * @param token Token JWT
     * @return Thời điểm hết hạn
     */
    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    /**
     * Trích xuất một claim cụ thể từ token.
     */
    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    /**
     * Trích xuất tất cả claim của token.
     */
    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSignKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Kiểm tra token đã hết hạn chưa.
     */
    private Boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    /**
     * Xác minh token theo thông tin người dùng.
     * @param token Token JWT
     * @param userDetails UserDetails của Spring Security
     * @return true nếu token hợp lệ
     */
    public Boolean validateToken(String token, UserDetails userDetails) {
        if (!(userDetails instanceof com.bcm.security.UserPrincipal principal) || !principal.isEnabled()
                || principal.getTokenVersion() == null) return false;
        try {
            Claims claims = extractAllClaims(token);
            // Refresh token theo định danh bất biến khi email đổi. Access token vẫn ràng buộc với subject của nó.
            boolean subjectMatches = TOKEN_TYPE_REFRESH.equalsIgnoreCase(claims.get(CLAIM_TOKEN_TYPE, String.class))
                    || principal.getUsername().equals(claims.getSubject());
            return subjectMatches && !isTokenExpired(token)
                    && principal.getId().equals(claims.get(CLAIM_USER_ID, String.class))
                    && principal.getTokenVersion().equals(claims.get(CLAIM_TOKEN_VERSION, Long.class));
        } catch (io.jsonwebtoken.JwtException | IllegalArgumentException ex) {
            // Từ chối các phiên bản cũ dùng timestamp và token thiếu mốc thu hồi hoặc có mốc sai định dạng.
            return false;
        }
    }

    /**
     * Xác minh token mà không cần thông tin người dùng.
     * Kiểm tra chữ ký qua extractAllClaims() để từ chối token bị sửa,
     * sau đó kiểm tra hết hạn. Token có chữ ký giả sẽ khiến
     * parseSignedClaims() thất bại và kết quả kiểm tra là false.
     * @param token Token JWT
     * @return true nếu chữ ký hợp lệ và token chưa hết hạn
     */
    public Boolean validateToken(String token) {
        try {
            extractAllClaims(token);
            return !isTokenExpired(token);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Trích xuất loại token từ claim typ.
     */
    public String extractTokenType(String token) {
        try {
            return extractClaim(token, claims -> claims.get(CLAIM_TOKEN_TYPE, String.class));
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Trích xuất UUID người dùng từ claim uid.
     */
    public String extractUserId(String token) {
        try {
            return extractClaim(token, claims -> claims.get(CLAIM_USER_ID, String.class));
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Trích xuất danh sách vai trò từ claim roles.
     */
    @SuppressWarnings("unchecked")
    public java.util.List<String> extractRoles(String token) {
        try {
            return extractClaim(token, claims -> claims.get(CLAIM_ROLES, java.util.List.class));
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Kiểm tra token có phải access token hay không.
     * Chấp nhận token có typ là ACCESS hoặc thiếu typ để tương thích ngược.
     * Luôn từ chối token REFRESH.
     */
    public Boolean isAccessToken(String token) {
        String typ = extractTokenType(token);
        return !TOKEN_TYPE_REFRESH.equalsIgnoreCase(typ);
    }

    /**
     * Kiểm tra token có được đánh dấu rõ là REFRESH hay không.
     */
    public Boolean isRefreshToken(String token) {
        String typ = extractTokenType(token);
        return TOKEN_TYPE_REFRESH.equalsIgnoreCase(typ);
    }
}
