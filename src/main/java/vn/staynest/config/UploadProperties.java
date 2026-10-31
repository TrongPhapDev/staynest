package vn.staynest.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import java.util.List;

   
                                                               
                                                                        
  
                   
         
              
                            
                               
                                                        
                                                      
   
@Component
@ConfigurationProperties(prefix = "app.upload")
public class UploadProperties {

                                                                    
    private String baseDir = "./uploads";

                                                           
    private long maxFileSize = 5_242_880L;

                                         
    private List<String> allowedExtensions = List.of("jpg", "jpeg", "png", "gif", "webp");

                                                                
    private List<String> allowedFolders = List.of("avatars", "properties", "rooms");

                                                                         

    public String getBaseDir() {
        return baseDir;
    }

    public void setBaseDir(String baseDir) {
        this.baseDir = baseDir;
    }

    public long getMaxFileSize() {
        return maxFileSize;
    }

    public void setMaxFileSize(long maxFileSize) {
        this.maxFileSize = maxFileSize;
    }

    public List<String> getAllowedExtensions() {
        return allowedExtensions;
    }

    public void setAllowedExtensions(List<String> allowedExtensions) {
        this.allowedExtensions = allowedExtensions;
    }

    public List<String> getAllowedFolders() {
        return allowedFolders;
    }

    public void setAllowedFolders(List<String> allowedFolders) {
        this.allowedFolders = allowedFolders;
    }
}
