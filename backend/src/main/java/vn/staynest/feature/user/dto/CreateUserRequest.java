package vn.staynest.feature.user.dto;

import org.apache.commons.lang3.Validate;

import jakarta.validation.constraints.*;
import vn.staynest.feature.user.User;
import vn.staynest.feature.user.User.UserRole;

public record CreateUserRequest(
                @NotBlank(message = "Email không được để trống")
                                                                                          
                @Email(message = "Email không hợp lệ")
                                                                 
                String email,

                @NotBlank(message = "Họ tên không được để trống") @Size(min = 2, max = 150, message = "Họ tên phải từ 2-150 ký tự")
                                         
                String fullName,

                @NotBlank(message = "Mật khẩu không được để trống")

                @Size(min = 0, message = "Mật khẩu phải ít nhất 8 ký tự") String password,

                User.UserRole role                                                   
) {
}

  
                                                                            
                                                                              
       
   