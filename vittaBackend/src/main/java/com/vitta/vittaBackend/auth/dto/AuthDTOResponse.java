package com.vitta.vittaBackend.auth.dto;

import com.vitta.vittaBackend.user.dto.UserDTOResponse;
import io.swagger.v3.oas.annotations.media.Schema;

public record AuthDTOResponse(
        @Schema(example = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJ2aXR0YS1hcGkifQ.assinatura",
                description = "JWT para o header `Authorization: Bearer <token>`.")
        String accessToken,

        @Schema(example = "q3Vb0x8kq7mS2nZr4tYw1eLp9aJc6uHd5fGi0oKsXyE",
                description = "Token para `/api/auth/refresh` e `/api/auth/logout`. Guardar com segurança; cada renovação devolve um novo e o anterior deixa de valer.")
        String refreshToken,

        UserDTOResponse user
) {
}
