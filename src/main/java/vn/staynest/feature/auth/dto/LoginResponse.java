package vn.staynest.feature.auth.dto;

public record LoginResponse(
                String accessToken,
                long expiresIn, // don vi giay
                AuthUserResponse user // thong tin user duoc phep cong khai
) {

}
