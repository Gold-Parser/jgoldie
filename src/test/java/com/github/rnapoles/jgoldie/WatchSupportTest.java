package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The test-case folder scan and the change loop behind {@code --watch}, through their package-private API. */
class WatchSupportTest {

    private static List<Path> testCases(Path folder, String ext) throws Exception {
        var m = Class.forName("com.github.rnapoles.jgoldie.tools.WatchSupport")
                .getDeclaredMethod("testCases", Path.class, String.class);
        m.setAccessible(true);
        @SuppressWarnings("unchecked") List<Path> r = (List<Path>) m.invoke(null, folder, ext);
        return r;
    }

    @Test
    void folderScanFindsFilesRecursivelyInSortedOrderAndSkipsGeneratedAndHiddenFiles() throws Exception {
        Path dir = ToolTestSupport.folder();
        ToolTestSupport.write(dir, "b.calc", "1");
        ToolTestSupport.write(dir, "a.calc", "1");
        ToolTestSupport.write(dir, "sub/c.calc", "1");
        ToolTestSupport.write(dir, "a.calc.pt.json", "{}");
        ToolTestSupport.write(dir, "a.calc.tk.json", "{}");
        ToolTestSupport.write(dir, ".hidden", "x");
        
        List<Path> names = testCases(dir, "").stream()
                .map(dir::relativize)
                .toList();
                
        assertEquals(
                List.of(Path.of("a.calc"), Path.of("b.calc"), Path.of("sub", "c.calc")),
                names
        );
    }

    @Test
    void extensionFilterIgnoresCaseAndAcceptsTheDot() throws Exception {
        Path dir = ToolTestSupport.folder();
        ToolTestSupport.write(dir, "a.CALC", "1");
        ToolTestSupport.write(dir, "b.txt", "1");
        assertEquals(1, testCases(dir, "calc").size());
        assertEquals(1, testCases(dir, ".calc").size());
    }
}
