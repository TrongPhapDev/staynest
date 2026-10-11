package vn.staynest.feature.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import vn.staynest.feature.auth.dto.AuthUserResponse;
import vn.staynest.feature.auth.dto.LoginRequest;
import vn.staynest.feature.auth.dto.LoginResponse;
import vn.staynest.feature.auth.dto.RegisterRequest;
import vn.staynest.feature.auth.dto.RegisterResponse;

public interface AuthService {
    RegisterResponse register(RegisterRequest request);

    LoginResponse login(LoginRequest request, HttpServletResponse response);

    LoginResponse refresh(HttpServletRequest request, HttpServletResponse response);

    void logout(HttpServletRequest request, HttpServletResponse response);

    AuthUserResponse getMe(String email);
}
