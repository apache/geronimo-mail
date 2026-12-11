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

package org.apache.geronimo.specs.activation.registry;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import jakarta.activation.MimeTypeEntry;

import junit.framework.TestCase;

public class TablesTest extends TestCase {

    public void testMailcapExactThenWildcard() {
        MailcapTable table = new MailcapTable();
        table.appendToMailcap("text/*;; x-java-view=Star");
        table.appendToMailcap("text/plain;; x-java-view=Plain; x-java-edit=Edit");
        Map<String, List<String>> list = table.getMailcapList("text/plain");
        assertEquals(Arrays.asList("Plain", "Star"), list.get("view"));
        assertEquals(Arrays.asList("Edit"), list.get("edit"));
        assertEquals(Arrays.asList("Star"), table.getMailcapList("text/html").get("view"));
        assertNull(table.getMailcapList("image/gif"));
        assertNull(table.getMailcapFallbackList("text/plain"));
        assertEquals(Arrays.asList("text/*", "text/plain"), Arrays.asList(table.getMimeTypes()));
    }

    public void testMailcapFallbackEntriesAreSeparate() {
        MailcapTable table = new MailcapTable();
        table.appendToMailcap("text/plain;; x-java-view=Fallback; x-java-fallback-entry=true");
        assertNull(table.getMailcapList("text/plain"));
        assertEquals(Arrays.asList("Fallback"), table.getMailcapFallbackList("text/plain").get("view"));
    }

    public void testMailcapContinuationLinesAndComments() {
        MailcapTable table = new MailcapTable();
        table.appendToMailcap("# a comment\ntext/plain;; \\\n  x-java-view=Continued\n\n");
        assertEquals(Arrays.asList("Continued"), table.getMailcapList("TEXT/PLAIN").get("view"));
    }

    public void testMailcapSkipsMalformedFields() {
        MailcapTable table = new MailcapTable();
        table.appendToMailcap("text/plain; lp %s; \"odd\"; x-java-view=AfterJunk");
        assertEquals(Arrays.asList("AfterJunk"), table.getMailcapList("text/plain").get("view"));
        assertEquals(1, table.getNativeCommands("text/plain").length);
    }

    public void testMimeTypesBothFormats() {
        MimeTypeTable table = new MimeTypeTable();
        table.appendToRegistry("text/html html htm # comment\n"
            + "type=application/x-foo exts=\"foo,bar\" desc=\"Foo\"");
        MimeTypeEntry entry = table.getMimeTypeEntry("htm");
        assertEquals("text/html", entry.getMIMEType());
        assertEquals("htm", entry.getFileExtension());
        assertEquals("application/x-foo", table.getMIMETypeString("foo"));
        assertEquals("application/x-foo", table.getMIMETypeString("bar"));
        assertNull(table.getMIMETypeString("comment"));
        assertNull(table.getMimeTypeEntry(null));
    }
}
