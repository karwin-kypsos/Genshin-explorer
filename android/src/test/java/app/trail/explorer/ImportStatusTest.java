package app.trail.explorer;
import org.junit.Test;
import static org.junit.Assert.*;

public class ImportStatusTest {
    @Test public void distinguishesFailures(){
        assertTrue(ImportStatus.explain("Sign in to confirm").startsWith("ACCESS"));
        assertTrue(ImportStatus.explain("HTTP Error 403").startsWith("REFUSED"));
        assertTrue(ImportStatus.explain("Connection timed out").startsWith("NETWORK"));
        assertTrue(ImportStatus.explain("Requested format is not available").startsWith("FORMAT"));
        assertTrue(ImportStatus.explain("file is larger than max-filesize").startsWith("SIZE"));
        assertTrue(ImportStatus.explain("does not pass filter").startsWith("DURATION"));
        assertTrue(ImportStatus.explain("No space left").startsWith("STORAGE"));
    }
    @Test public void hidesPrivateDetails(){
        assertFalse(ImportStatus.explain("https://example.invalid/?secret").contains("secret"));
        assertTrue(ImportStatus.explain(null).startsWith("IMPORT"));
    }
}
