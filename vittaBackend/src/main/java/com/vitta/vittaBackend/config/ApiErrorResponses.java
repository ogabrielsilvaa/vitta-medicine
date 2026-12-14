package com.vitta.vittaBackend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Respostas de erro reutilizáveis do Swagger ({@code ProblemDetail} com exemplo em português).
 * Nos controllers: {@code @ApiResponse(responseCode = "404", ref = ApiErrorResponses.X)}.
 */
public final class ApiErrorResponses {

    private static final String PREFIX = "#/components/responses/";

    public static final String BAD_REQUEST = PREFIX + "BadRequest";
    public static final String VALIDATION = PREFIX + "ValidationError";
    public static final String UNAUTHORIZED = PREFIX + "Unauthorized";
    public static final String INVALID_CREDENTIALS = PREFIX + "InvalidCredentials";
    public static final String SESSION_EXPIRED = PREFIX + "SessionExpired";
    public static final String EMAIL_IN_USE = PREFIX + "EmailInUse";
    public static final String WRONG_CURRENT_PASSWORD = PREFIX + "WrongCurrentPassword";
    public static final String PHOTO_MISSING = PREFIX + "PhotoMissing";
    public static final String PHOTO_TOO_LARGE = PREFIX + "PhotoTooLarge";
    public static final String PHOTO_UNSUPPORTED = PREFIX + "PhotoUnsupported";
    public static final String MEDICATION_NOT_FOUND = PREFIX + "MedicationNotFound";
    public static final String MEDICATION_NAME_IN_USE = PREFIX + "MedicationNameInUse";
    public static final String MEDICATION_IN_ACTIVE_TREATMENT = PREFIX + "MedicationInActiveTreatment";
    public static final String TREATMENT_NOT_FOUND = PREFIX + "TreatmentNotFound";
    public static final String TREATMENT_NOT_ACTIVE = PREFIX + "TreatmentNotActive";
    public static final String TREATMENT_SCHEDULE = PREFIX + "TreatmentSchedule";
    public static final String TREATMENT_UPDATE_REJECTED = PREFIX + "TreatmentUpdateRejected";
    public static final String DOSE_NOT_FOUND = PREFIX + "DoseNotFound";
    public static final String PERIOD = PREFIX + "Period";
    public static final String DOSE_TAKE_REJECTED = PREFIX + "DoseTakeRejected";
    public static final String DOSE_LOG_NOT_FOUND = PREFIX + "DoseLogNotFound";

    private static final String PROBLEM_SCHEMA = "ProblemDetail";
    private static final String PROBLEM_JSON = "application/problem+json";

    private ApiErrorResponses() {
    }

    static void addTo(Components components) {
        components.addSchemas(PROBLEM_SCHEMA, problemSchema());

        add(components, BAD_REQUEST, "Requisição incompleta (ex.: a parte `photo` não foi enviada).",
                problem(400, "Dados inválidos", "Algum dado enviado é inválido. Confira as informações e tente novamente.", "/api/users/me/photo", null));
        add(components, VALIDATION, "Dados inválidos. O campo `errors` traz a mensagem de cada campo.",
                problem(400, "Dados inválidos", "Alguns dados estão inválidos. Confira os campos e tente novamente.", "/api/users",
                        Map.of("phone", "Informe o telefone com DDD, por exemplo (11) 91234-5678.")));
        add(components, UNAUTHORIZED, "Token ausente, inválido ou expirado, sessão encerrada (logout, troca de senha) ou conta excluída.",
                problem(401, "Não autenticado", "Sua sessão expirou ou você não está conectado. Entre na sua conta novamente.", "/api/users/me", null));
        add(components, INVALID_CREDENTIALS, "E-mail ou senha incorretos, ou conta excluída.",
                problem(401, "Não autenticado", "E-mail ou senha incorretos.", "/api/auth/login", null));
        add(components, SESSION_EXPIRED, "Refresh token inexistente, vencido, já usado ou de sessão encerrada, ou conta excluída. O app deve voltar para o login.",
                problem(401, "Não autenticado", "Sua sessão expirou. Entre na sua conta novamente.", "/api/auth/refresh", null));
        add(components, EMAIL_IN_USE, "Já existe uma conta ativa com este e-mail.",
                problem(409, "Conflito", "Já existe uma conta com este e-mail.", "/api/users", null));
        add(components, WRONG_CURRENT_PASSWORD, "A senha atual informada não confere.",
                problem(422, "Operação não permitida", "A senha atual está incorreta.", "/api/users/me/password", null));
        add(components, MEDICATION_NOT_FOUND, "O medicamento não existe, foi excluído ou é de outro usuário.",
                problem(404, "Não encontrado", "Medicamento não encontrado.", "/api/medications/1", null));
        add(components, MEDICATION_NAME_IN_USE, "Já existe outro medicamento ativo do usuário com este nome (sem diferenciar maiúsculas).",
                problem(409, "Conflito", "Você já tem um medicamento com este nome.", "/api/medications", null));
        add(components, MEDICATION_IN_ACTIVE_TREATMENT, "O medicamento está em um tratamento ativo.",
                problem(409, "Conflito", "Este medicamento está em um tratamento ativo. Encerre ou exclua o tratamento antes de excluir o medicamento.", "/api/medications/1", null));
        add(components, TREATMENT_NOT_FOUND, "O tratamento não existe, foi excluído ou é de outro usuário.",
                problem(404, "Não encontrado", "Tratamento não encontrado.", "/api/treatments/1", null));
        add(components, TREATMENT_NOT_ACTIVE, "O tratamento já foi encerrado.",
                problem(422, "Operação não permitida", "Este tratamento já foi encerrado e não pode ser alterado.", "/api/treatments/1/complete", null));
        add(components, TREATMENT_SCHEDULE, "Duração acima de 1 ano, ou nenhuma dose ficaria agendada (ex.: término no passado).",
                problem(422, "Operação não permitida", "O tratamento pode durar no máximo 1 ano.", "/api/treatments", null));
        add(components, TREATMENT_UPDATE_REJECTED, "Tratamento já encerrado; término antes do início; duração acima de 1 ano; "
                        + "nenhuma dose ficaria agendada; ou intervalo/horários que não combinam com a frequência do tratamento.",
                problem(422, "Operação não permitida", "Os horários só valem para tratamento de \"horários fixos\".", "/api/treatments/1", null));
        add(components, DOSE_NOT_FOUND, "A dose não existe, é de um tratamento excluído ou é de outro usuário.",
                problem(404, "Não encontrado", "Dose não encontrada.", "/api/doses/1", null));
        add(components, PERIOD, "A data final é antes da inicial, ou o período passa de 62 dias.",
                problem(422, "Operação não permitida", "Escolha um período de até 62 dias.", "/api/doses", null));
        add(components, DOSE_TAKE_REJECTED, "A dose já foi tomada, ou faltam mais de 2 horas para o horário dela.",
                problem(422, "Operação não permitida", "Esta dose já foi marcada como tomada.", "/api/doses/1/take", null));
        add(components, DOSE_LOG_NOT_FOUND, "O registro não existe, é de um tratamento excluído ou é de outro usuário.",
                problem(404, "Não encontrado", "Registro de dose tomada não encontrado.", "/api/dose-logs/1", null));
        add(components, PHOTO_MISSING, "O arquivo enviado está vazio.",
                problem(422, "Operação não permitida", "Nenhuma foto foi enviada.", "/api/users/me/photo", null));
        add(components, PHOTO_TOO_LARGE, "Foto acima de 5 MB.",
                problem(413, "Arquivo muito grande", "O arquivo enviado é grande demais.", "/api/users/me/photo", null));
        add(components, PHOTO_UNSUPPORTED, "O arquivo não é JPG, PNG nem WebP.",
                problem(415, "Formato não suportado", "Envie uma foto no formato JPG, PNG ou WebP.", "/api/users/me/photo", null));
    }

    private static void add(Components components, String ref, String description, Map<String, Object> example) {
        MediaType mediaType = new MediaType()
                .schema(new Schema<>().$ref(PROBLEM_SCHEMA))
                .example(example);
        components.addResponses(ref.substring(PREFIX.length()), new ApiResponse()
                .description(description)
                .content(new Content().addMediaType(PROBLEM_JSON, mediaType)));
    }

    private static Map<String, Object> problem(int status, String title, String detail, String instance, Map<String, String> errors) {
        Map<String, Object> example = new LinkedHashMap<>();
        example.put("type", "about:blank");
        example.put("title", title);
        example.put("status", status);
        example.put("detail", detail);
        example.put("instance", instance);
        if (errors != null) {
            example.put("errors", errors);
        }
        return example;
    }

    private static Schema<?> problemSchema() {
        return new ObjectSchema()
                .description("Erro no formato RFC 7807. O app deve mostrar o `detail` ao usuário.")
                .addProperty("type", new StringSchema().example("about:blank"))
                .addProperty("title", new StringSchema().example("Dados inválidos"))
                .addProperty("status", new IntegerSchema().example(400))
                .addProperty("detail", new StringSchema().example("Alguns dados estão inválidos. Confira os campos e tente novamente."))
                .addProperty("instance", new StringSchema().example("/api/users"))
                .addProperty("errors", new MapSchema()
                        .additionalProperties(new StringSchema())
                        .description("Só nos erros de validação: mensagem por campo."));
    }
}
