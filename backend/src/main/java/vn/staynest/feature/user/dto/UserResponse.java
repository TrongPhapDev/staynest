package vn.staynest.feature.user.dto;

import java.time.LocalDateTime;

import vn.staynest.feature.user.User;

public record UserResponse(
        Long id,
        String email,
        String fullName,
        User.UserRole role,
        LocalDateTime createdAt) {
    public static UserResponse fromEntity(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getCreatedAt());
    }
}

  
                                                                   
                                                                           
         
   

  
                                                                             
         
                                                                                
   

  
                                                                             
                                                         
   