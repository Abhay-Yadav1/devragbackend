package com.example.ragcorebackend.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class JwtUserExtractor {

    /**
     * AuthRagServer dwara inject kiya gaya `user_id` claim safely nikaalta hai.
     * Agar koi `client_credentials` token bhej de (jisme user_id nahi hota), toh clear 403 error dega.
     */
    public Long requireUserId(Jwt jwt) {
        Object rawId = jwt.getClaim("user_id");
        if (rawId instanceof Number num) {
            return num.longValue();
        }
        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Access token is missing 'user_id' claim. Authenticate as a logged-in user (Authorization Code flow)."
        );
    }
}