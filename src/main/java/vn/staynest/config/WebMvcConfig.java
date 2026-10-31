package vn.staynest.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

   
                    
                                                      
                                                             
   
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final UploadProperties uploadProperties;

    public WebMvcConfig(UploadProperties uploadProperties) {
        this.uploadProperties = uploadProperties;
    }

       
                          
                                                                                       
                                                      
       
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                                                     
                .allowedOrigins(
                        "http://localhost:3000",
                        "http://localhost:3001"                                
                )
                                            
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                                                                                 
                .allowedHeaders("*")
                                                                                  
                .allowCredentials(true)
                                                                           
                .maxAge(3600);
    }

       
                                                
                                                                   
      
                                                                          
       
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String baseDir = uploadProperties.getBaseDir();

                                       
        if (!baseDir.endsWith("/") && !baseDir.endsWith("\\")) {
            baseDir = baseDir + "/";
        }

                                                      
                                                                    
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:" + baseDir);
    }
}
