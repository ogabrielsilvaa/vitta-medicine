package com.vitta.vittaBackend.user.dto;

import com.vitta.vittaBackend.user.User;
import io.swagger.v3.oas.annotations.media.Schema;

public record UserDTOResponse(
        @Schema(example = "1")
        Integer id,

        @Schema(example = "Maria Aparecida da Silva")
        String name,

        @Schema(example = "11912345678", description = "Só os dígitos, com DDD.")
        String phone,

        @Schema(example = "maria@email.com")
        String email,

        @Schema(example = "https://res.cloudinary.com/<cloud>/image/authenticated/s--assinatura--/c_limit,f_auto,h_800,q_auto,w_800/v1/vitta/dev/users/<id>",
                description = "URL assinada da foto, gerada a cada resposta (não guardar). `null` sem foto.",
                nullable = true)
        String photoUrl
) {

    public static UserDTOResponse of(User user, String photoUrl) {
        return new UserDTOResponse(user.getId(), user.getName(), user.getPhone(), user.getEmail(), photoUrl);
    }
}
