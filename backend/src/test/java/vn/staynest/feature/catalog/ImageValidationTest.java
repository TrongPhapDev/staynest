package vn.staynest.feature.catalog;
import org.junit.jupiter.api.Test;
import vn.staynest.exception.InvalidRequestException;
import static org.junit.jupiter.api.Assertions.*;
class ImageValidationTest {
    @Test void rejectsExecutableSvgAndOversizedData(){
        assertThrows(InvalidRequestException.class,()->ImageValidation.contentType("<svg onload='alert(1)'/>".getBytes()));
        assertThrows(InvalidRequestException.class,()->ImageValidation.contentType(new byte[2*1024*1024+1]));
        assertThrows(InvalidRequestException.class,()->ImageValidation.contentType(new byte[0]));
    }
    @Test void detectsTypeFromBytesRatherThanClientFilename(){assertEquals("image/jpeg",ImageValidation.contentType(new byte[]{(byte)255,(byte)216,(byte)255,0}));}
}
