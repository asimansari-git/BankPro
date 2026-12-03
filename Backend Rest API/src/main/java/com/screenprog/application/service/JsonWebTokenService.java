package com.screenprog.application.service;

import com.screenprog.application.config.JsonProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Service class responsible for generating and validating JSON Web Tokens (JWT).
 * The JsonWebTokenService class provides methods for creating JWTs, retrieving claims, and verifying
 * the authenticity of the tokens. The tokens are signed using an HMAC SHA-256
 * algorithm with a secret key.
 *
 * <p>The secret key is generated upon the instantiation of this service and remains
 * constant for the duration of the application's runtime. The tokens generated
 * by this service are valid for a predetermined amount of time, which can be
 * configured as needed.</p>
 *
 * This service is typically used in conjunction with Spring Security to manage
 * authentication and authorization in a web application.
 *
 * @see <a href="https://www.baeldung.com/java-json-web-tokens-jjwt">Baeldung: JSON Web Tokens</a>
 * @see <a href="https://www.baeldung.com/java-hmac-sha-256">Baeldung: HmacSHA256</a>
 * @see SecretKey
 * @see Claims
 * @see Jwts
 */
@Service
public class JsonWebTokenService {

    private final JsonProperties jsonProperties;
    private final SecretKey signingKey;

    public JsonWebTokenService(JsonProperties jsonProperties) {
        this.jsonProperties = jsonProperties;
        byte[] decodedKey = Decoders.BASE64.decode(jsonProperties.secretKey());
        if (decodedKey.length < 32) {
            throw new IllegalStateException("app.jwt.secret-key must decode to atleast 256 bits (32 bytes) for HSA256");
        }
        this.signingKey = Keys.hmacShaKeyFor(decodedKey);
    }

    /**
     * Here in this constructor a secret key is generated the reason behind generating.
     * it in constructor is to get a single secret key for every login.
     * HmacSHA256 is one of the algorithm.
     * Base64.getEncoder().encodeToString(byte[]) is used to covert byte[] (generated key) into string.
     * @see <a href="https://www.baeldung.com/java-hmac-sha-256">Baeldung: HmacSHA256</a>
     * @see KeyGenerator
     * @see SecretKey
     * @deprecated because now we have moved to a secret key (.env configured) which can be changed at run time or can be used in other microservices
     * */
    /*
    JsonWebTokenService(){
        try {
            KeyGenerator keyGenerator = KeyGenerator.getInstance("HmacSHA256");
            SecretKey generatedKey = keyGenerator.generateKey();
            secretKey = Base64.getEncoder().encodeToString(generatedKey.getEncoded());

        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
    */

    /**
     * Generates a json web token for the given username. The token is valid for 30 minutes.
     * @param username the username to generate the token for.
     * @return {@link String} the json web token.
     * */
    public String generateToken(String username) {
        return generateToken(username, 0L);
    }

    public String generateToken(String username, long tokenVersion) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("tv", tokenVersion);
        long now = System.currentTimeMillis();

        return Jwts.builder()
                .claims(claims)
                .subject(username)
                .issuedAt(new Date(now))
                .expiration(new Date(now + jsonProperties.expiryDuration()))
                .signWith(signingKey)
                .compact();
    }

    /**
     * Extracts the username from the provided JWT token.
     *
     * @param token the JSON Web Token from which the username is to be extracted.
     * @return {@link String} the username contained in the JWT token.
     */
    public String extractUsername(String token) {
        return extractClaims(token, Claims::getSubject);
    }

    /**
     * This method extracts the asked claims.
     * R is the return type of this method and Function's as well.
     * @param token the JSON Web Token from which the claims are to be extracted.
     * @param claimsResolver function which accepts the claims and returns the requested claim.
     * @see JsonWebTokenService#extractAllClaims
     * @see Claims
     * */
    private <R> R extractClaims(String token, Function<Claims, R> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }


    /**
     * This method extracts all the claims from the provided JWT token.
     * The extracted claims contain the username and other information.
     *
     * @param token the JSON Web Token from which the claims are to be extracted
     * @return {@link Claims} object containing the extracted claims
     * @see Jwts
     */
    public  Claims extractAllClaims(String token) {
        return Jwts
                .parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * This method is used to validate the given JWT token against the
     * provided UserDetails.
     * <p>
     * It checks if the token is valid and the username contained in the
     * token matches the username of the provided UserDetails.
     * </p>
     * @param token the JSON Web Token to be validated
     * @param userDetails the UserDetails against which the token is to be validated
     * @return boolean indicating whether the token is valid or not
     * @see JsonWebTokenService#extractUsername
     */
    public boolean validateToken(String token, UserDetails userDetails) {
        try {
            return validateClaims(extractAllClaims(token), userDetails);
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public boolean validateClaims(Claims claims, UserDetails userDetails) {
        if (claims == null || userDetails == null) return false;
        String username = claims.getSubject();
        Date expiration = claims.getExpiration();
        if (username == null || !username.equals(userDetails.getUsername()) || expiration == null || !expiration.after(new Date())) {
            return false;
        }
        if (userDetails instanceof com.screenprog.application.model.UserPrincipal principal) {
            Number tv = claims.get("tv", Number.class);
            return tv != null && tv.longValue() == principal.getTokenVersion();
        }
        return true;
    }
    
}

