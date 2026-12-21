package com.ponteTrack.ponteTrack.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException
    ) throws IOException {
        SecurityJsonWriter.writeError(
                response,
                request,
                HttpServletResponse.SC_UNAUTHORIZED,
                "Non autorisé",
                "Authentification requise ou jeton d'accès invalide/expiré."
        );
    }
}
