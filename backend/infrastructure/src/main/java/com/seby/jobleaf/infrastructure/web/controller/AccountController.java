package com.seby.jobleaf.infrastructure.web.controller;

import com.seby.jobleaf.apis.generated.AccountApi;
import com.seby.jobleaf.apis.generated.model.DeleteAccountResponse;
import com.seby.jobleaf.domain.port.in.user.DeleteMyAccountUseCase;
import com.seby.jobleaf.infrastructure.web.security.AccessTokenCookies;
import com.seby.jobleaf.infrastructure.web.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter implementing generated {@link AccountApi}: the logged-in user's own account.
 * <p>
 * The security filter chain requires ROLE_JOB_SEEKER ({@code jobSeekerPaths}) and a CSRF token. The user always comes
 * from the token, so nobody can delete someone else's account.
 */
@RestController
@RequiredArgsConstructor
public class AccountController implements AccountApi {

    static final String DELETED_MESSAGE = "Your account and all your data were deleted";

    private final DeleteMyAccountUseCase deleteMyAccountUseCase;
    private final AccessTokenCookies accessTokenCookies;

    /**
     * {@inheritDoc}
     * <p>
     * Clears the access token cookie like a logout, so the browser is signed out right away.
     */
    @Override
    public ResponseEntity<DeleteAccountResponse> deleteMyAccount() {
        deleteMyAccountUseCase.deleteMyAccount(AuthenticatedUser.current().id());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, accessTokenCookies.clear().toString())
                .body(new DeleteAccountResponse(DELETED_MESSAGE));
    }
}
