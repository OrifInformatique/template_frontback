package ch.sectioninformatique.template.template.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

/**
 * Body of {@code POST /oauth2/token}, sent by the frontend and relayed to
 * spring-auth's {@code POST /oauth2/token}: the one-time code and user id
 * received in the redirect URL after an Azure login. The field names must
 * match spring-auth's {@code AuthCodeExchangeDto}.
 *
 * @param userId spring-auth id of the user who logged in
 * @param code   one-time authentication code
 */
@Builder
public record AuthCodeDto(
    @NotNull Long userId,
    @NotBlank String code
) {}
