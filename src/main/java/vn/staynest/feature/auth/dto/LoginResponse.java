package vn.staynest.feature.auth.dto;

public record LoginResponse(
                String accessToken,
                long expiresIn,               
                AuthUserResponse user                                      
) {

}
