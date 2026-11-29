package com.localcanvas.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DatasetCaptionMatcherTest {
    @Test
    public void keyMatchesImageAndTxtBasenamesCaseInsensitively() {
        assertEquals("character 01", DatasetCaptionMatcher.key("Folder/Character 01.PNG"));
        assertEquals("character 01", DatasetCaptionMatcher.key("character 01.txt"));
    }

    @Test
    public void normalizeCollapsesCaptionWhitespace() {
        assertEquals("one two three", DatasetCaptionMatcher.normalize(" one\r\ntwo  three "));
        assertEquals("", DatasetCaptionMatcher.normalize(" \n\r "));
    }
}

