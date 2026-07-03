package com.eka.auth.infrastructure.oauth2;

import com.eka.auth.domain.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcReactiveOAuth2UserService;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Service
@RequiredArgsConstructor
public class OAuth2UserService extends OidcReactiveOAuth2UserService {

    private final UserService userService;

    @Override
    public Mono<OidcUser> loadUser(OidcUserRequest userRequest) {
        return super.loadUser(userRequest)
                .flatMap(oidcUser -> {
                    String email = oidcUser.getEmail();
                    String name = oidcUser.getFullName() != null
                            ? oidcUser.getFullName() : oidcUser.getGivenName();
                    String provider = userRequest.getClientRegistration().getRegistrationId();

                    return Mono.fromCallable(() -> userService.findOrCreate(email, name, provider))
                            .subscribeOn(Schedulers.boundedElastic())
                            .thenReturn(oidcUser);
                });
    }
}
