package vn.staynest.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import vn.staynest.feature.catalog.ImageValidation;
import static org.junit.jupiter.api.Assertions.*;

class DemoImageSeederTest {
    @Test void bundledAssetsAreSupportedImagesNotFrontendPaths() throws Exception {
        for(String name:java.util.List.of("courtyard.webp","room.webp","lobby.webp","family.webp","bathroom.webp","beach.jpg","hanoi.jpg")){
            var bytes=new ClassPathResource("seed-media/"+name).getContentAsByteArray();
            assertTrue(ImageValidation.contentType(bytes).startsWith("image/"));
        }
    }
}
