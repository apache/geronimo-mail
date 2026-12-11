/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package jakarta.activation;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import jakarta.activation.spi.MimeTypeRegistryProvider;

import junit.framework.TestCase;

/**
 * Source priority and provider lookup of the 2.1 registry model.
 */
public class RegistrySourcesTest extends TestCase {

    public void testMailcapProgrammaticEntriesComeFirst() {
        MailcapCommandMap map = new MailcapCommandMap(stream("foo/bar;; x-java-view=FromStream; x-java-print=FromStream"));
        assertEquals("FromStream", map.getCommand("foo/bar", "view").getCommandClass());
        map.addMailcap("foo/bar;; x-java-view=Added");
        // added to the same first source, after the stream's entry
        assertEquals("FromStream", map.getCommand("foo/bar", "view").getCommandClass());
        CommandInfo[] all = map.getAllCommands("foo/bar");
        assertEquals(3, all.length);
        assertEquals("FromStream", all[0].getCommandClass());
        assertEquals("Added", all[1].getCommandClass());
        assertEquals("print", all[2].getCommandName());
        assertEquals("foo/bar", map.getMimeTypes()[0]);
    }

    public void testMailcapFallbackOnlyWhenNoRegularEntry() {
        MailcapCommandMap map = new MailcapCommandMap();
        map.addMailcap("foo/bar;; x-java-view=Fallback; x-java-fallback-entry=true");
        assertEquals("Fallback", map.getCommand("foo/bar", "view").getCommandClass());
        map.addMailcap("foo/*;; x-java-view=Wildcard");
        assertEquals("Wildcard", map.getCommand("foo/bar", "view").getCommandClass());
        CommandInfo[] preferred = map.getPreferredCommands("foo/bar");
        assertEquals(1, preferred.length);
        assertEquals("Wildcard", preferred[0].getCommandClass());
        assertEquals(2, map.getAllCommands("foo/bar").length);
    }

    public void testMailcapClassPathResource() {
        // src/test/resources/META-INF/mailcap
        CommandInfo info = new MailcapCommandMap().getCommand("application/x-geronimo-test", "view");
        assertNotNull(info);
        assertEquals("org.example.ClassPathViewer", info.getCommandClass());
    }

    public void testMailcapMissingFile() throws IOException {
        try {
            new MailcapCommandMap(new File(tempDir(), "missing").getPath());
            fail();
        } catch (FileNotFoundException expected) {
            // expected
        }
    }

    public void testMailcapFile() throws IOException {
        File file = write("mailcap", "foo/bar;; x-java-view=FromFile");
        assertEquals("FromFile", new MailcapCommandMap(file.getPath()).getCommand("FOO/Bar", "VIEW").getCommandClass());
    }

    public void testMimeTypesProgrammaticEntriesComeFirst() throws IOException {
        File file = write("mime.types", "text/x-from-file html");
        MimetypesFileTypeMap map = new MimetypesFileTypeMap(file.getPath());
        assertEquals("text/x-from-file", map.getContentType("index.html"));
        // other extensions still come from the default sources
        assertEquals("image/gif", map.getContentType("x.gif"));
    }

    public void testMimeTypesClassPathResource() {
        // src/test/resources/META-INF/mime.types
        assertEquals("application/x-geronimo-test", new MimetypesFileTypeMap().getContentType("x.gtest"));
    }

    public void testMimeTypesMissingFile() throws IOException {
        try {
            new MimetypesFileTypeMap(new File(tempDir(), "missing").getPath());
            fail();
        } catch (FileNotFoundException expected) {
            // expected
        }
    }

    public void testProviderFromSystemProperty() {
        String property = MimeTypeRegistryProvider.class.getName();
        System.setProperty(property, FixedProvider.class.getName());
        try {
            MimetypesFileTypeMap map = new MimetypesFileTypeMap();
            map.addMimeTypes("ignored by the fixed provider");
            assertEquals("text/x-fixed", map.getContentType("anything.at-all"));
        } finally {
            System.clearProperty(property);
        }
        assertEquals("application/octet-stream", new MimetypesFileTypeMap().getContentType("anything.at-all"));
    }

    public static class FixedProvider implements MimeTypeRegistryProvider {
        @Override
        public MimeTypeRegistry getByFileName(String name) {
            return getInMemory();
        }

        @Override
        public MimeTypeRegistry getByInputStream(InputStream inputStream) {
            return getInMemory();
        }

        @Override
        public MimeTypeRegistry getInMemory() {
            return new MimeTypeRegistry() {
                @Override
                public MimeTypeEntry getMimeTypeEntry(String file_ext) {
                    return new MimeTypeEntry("text/x-fixed", file_ext);
                }

                @Override
                public void appendToRegistry(String mime_types) {
                }
            };
        }
    }

    private static InputStream stream(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static File tempDir() {
        File dir = new File("target", "registry-test");
        dir.mkdirs();
        return dir;
    }

    private static File write(String name, String content) throws IOException {
        File file = new File(tempDir(), name);
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(content.getBytes(StandardCharsets.ISO_8859_1));
        }
        return file;
    }
}
