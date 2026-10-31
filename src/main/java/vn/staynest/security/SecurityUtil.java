package vn.staynest.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import vn.staynest.exception.ResourceNotFoundException;

   
                                                             
                                                                     
   
@Component
public class SecurityUtil {

       
                                                                
      
                           
                                                                    
       
    public String getCurrentUserEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResourceNotFoundException("Không tìm thấy thông tin xác thực");
        }

                                                                    
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getSubject();                                                   
        }

                                                                                
        return authentication.getName();
    }

       
                                                                  
      
                          
       
    public Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResourceNotFoundException("Không tìm thấy thông tin xác thực");
        }

        if (authentication.getPrincipal() instanceof Jwt jwt) {
                                                               
            return jwt.getClaim("userId");
        }

        throw new ResourceNotFoundException("Không đọc được userId từ token");
    }

       
                                                              
      
                                                            
       
    public String getCurrentUserRole() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResourceNotFoundException("Không tìm thấy thông tin xác thực");
        }

        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getClaim("role");
        }

        throw new ResourceNotFoundException("Không đọc được role từ token");
    }
}
