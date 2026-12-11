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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.activation.MailcapRegistry;

/**
 * The built-in {@link MailcapRegistry}: the entries of one mailcap source,
 * in the format described by RFC 1524 plus the {@code x-java-<verb>=<class>}
 * parameters (and {@code x-java-fallback-entry=true}) used by Jakarta
 * Activation.
 */
public class MailcapTable implements MailcapRegistry {

    // MIME type (lower case) -> verb -> class names, in the order they were added
    private final Map<String, Map<String, List<String>>> preferred = new LinkedHashMap<>();
    private final Map<String, Map<String, List<String>>> fallback = new LinkedHashMap<>();
    // MIME type (lower case) -> unparsed lines that had a view command
    private final Map<String, List<String>> nativeCommands = new LinkedHashMap<>();
    // every MIME type seen, in the order it was first seen
    private final Map<String, String> mimeTypes = new LinkedHashMap<>();

    public MailcapTable() {
    }

    /**
     * Reads every line of {@code reader} into this table. The reader is not closed.
     */
    public MailcapTable(final Reader reader) throws IOException {
        load(reader);
    }

    final void load(final Reader reader) throws IOException {
        final BufferedReader lines = new BufferedReader(reader);
        String line;
        StringBuilder continued = null;
        while ((line = lines.readLine()) != null) {
            // a trailing backslash continues the entry on the next line
            if (line.endsWith("\\")) {
                if (continued == null) {
                    continued = new StringBuilder();
                }
                continued.append(line, 0, line.length() - 1);
                continue;
            }
            if (continued != null) {
                line = continued.append(line).toString();
                continued = null;
            }
            addEntry(line);
        }
        if (continued != null) {
            addEntry(continued.toString());
        }
    }

    @Override
    public synchronized void appendToMailcap(final String mail_cap) {
        if (mail_cap == null) {
            return;
        }
        try {
            load(new java.io.StringReader(mail_cap));
        } catch (final IOException cannotHappen) {
            // reading from a String
        }
    }

    @Override
    public synchronized Map<String, List<String>> getMailcapList(final String mime_type) {
        return lookup(preferred, mime_type);
    }

    @Override
    public synchronized Map<String, List<String>> getMailcapFallbackList(final String mime_type) {
        return lookup(fallback, mime_type);
    }

    @Override
    public synchronized String[] getMimeTypes() {
        return mimeTypes.keySet().toArray(new String[0]);
    }

    @Override
    public synchronized String[] getNativeCommands(final String mime_type) {
        if (mime_type == null) {
            return new String[0];
        }
        final List<String> commands = nativeCommands.get(mime_type.toLowerCase(Locale.ENGLISH));
        return commands == null ? new String[0] : commands.toArray(new String[0]);
    }

    /**
     * Collects the commands of the exact type followed by those of the
     * primary type's wildcard, without changing the stored lists.
     */
    private static Map<String, List<String>> lookup(final Map<String, Map<String, List<String>>> table, final String mime_type) {
        if (mime_type == null) {
            return null;
        }
        final String type = mime_type.toLowerCase(Locale.ENGLISH);
        final Map<String, List<String>> exact = table.get(type);
        final String wildcardType = wildcard(type);
        final Map<String, List<String>> wildcard = wildcardType.equals(type) ? null : table.get(wildcardType);
        if (exact == null && wildcard == null) {
            return null;
        }
        final Map<String, List<String>> result = new LinkedHashMap<>();
        for (final Map<String, List<String>> source : new Map[] { exact, wildcard }) {
            if (source == null) {
                continue;
            }
            for (final Map.Entry<String, List<String>> verb : source.entrySet()) {
                result.computeIfAbsent(verb.getKey(), k -> new ArrayList<>()).addAll(verb.getValue());
            }
        }
        for (final Map.Entry<String, List<String>> verb : result.entrySet()) {
            verb.setValue(Collections.unmodifiableList(verb.getValue()));
        }
        return result;
    }

    private static String wildcard(final String type) {
        final int slash = type.indexOf('/');
        return slash == -1 ? type + "/*" : type.substring(0, slash + 1) + "*";
    }

    /**
     * Parses one mailcap entry.
     */
    private void addEntry(final String entry) {
        int index = skipSpace(entry, 0);
        if (index == entry.length() || entry.charAt(index) == '#') {
            return;
        }

        // primary type
        int start = index;
        index = getToken(entry, index);
        if (start == index) {
            return;
        }
        String mimeType = entry.substring(start, index);

        index = skipSpace(entry, index);
        if (index == entry.length() || entry.charAt(index) == '#') {
            return;
        }

        // sub-type, "*" if there is none
        if (entry.charAt(index) == '/') {
            index = skipSpace(entry, index + 1);
            start = index;
            index = getToken(entry, index);
            final String subType = entry.substring(start, index);
            mimeType = mimeType + '/' + (subType.isEmpty() ? "*" : subType);
        } else {
            mimeType = mimeType + "/*";
        }
        mimeType = mimeType.toLowerCase(Locale.ENGLISH);

        index = skipSpace(entry, index);
        if (index == entry.length() || entry.charAt(index) != ';') {
            return;
        }

        // the view command: anything up to the next ';' that is not empty
        index = skipSpace(entry, index + 1);
        if (index < entry.length() && entry.charAt(index) != ';') {
            nativeCommands.computeIfAbsent(mimeType, k -> new ArrayList<>()).add(entry);
            index = getMText(entry, index);
        }

        boolean isFallback = false;
        final Map<String, List<String>> commands = new LinkedHashMap<>();
        // the remaining fields are name[=value]
        while (index < entry.length() && entry.charAt(index) == ';') {
            index = skipSpace(entry, index + 1);
            start = index;
            index = getToken(entry, index);
            final String fieldName = entry.substring(start, index).toLowerCase(Locale.ENGLISH);
            index = skipSpace(entry, index);
            if (index < entry.length() && entry.charAt(index) == '=') {
                index = skipSpace(entry, index + 1);
                start = index;
                index = getMText(entry, index);
                final String value = entry.substring(start, index).trim();
                index = skipSpace(entry, index);
                if (fieldName.startsWith("x-java-") && fieldName.length() > 7) {
                    final String verb = fieldName.substring(7);
                    if (verb.equals("fallback-entry")) {
                        isFallback = "true".equalsIgnoreCase(value);
                    } else if (!value.isEmpty()) {
                        commands.computeIfAbsent(verb, k -> new ArrayList<>()).add(value);
                    }
                }
            } else if (index < entry.length() && entry.charAt(index) != ';') {
                // a malformed field; skip to the next separator
                index = getMText(entry, index);
            }
        }

        mimeTypes.putIfAbsent(mimeType, mimeType);
        final Map<String, List<String>> target = (isFallback ? fallback : preferred).computeIfAbsent(mimeType, k -> new LinkedHashMap<>());
        for (final Map.Entry<String, List<String>> command : commands.entrySet()) {
            target.computeIfAbsent(command.getKey(), k -> new ArrayList<>()).addAll(command.getValue());
        }
    }

    private static int skipSpace(final String s, int index) {
        while (index < s.length() && Character.isWhitespace(s.charAt(index))) {
            index++;
        }
        return index;
    }

    // a token ends at whitespace, a comment, or one of the RFC 2045 tspecials
    private static int getToken(final String s, int index) {
        while (index < s.length()) {
            final char c = s.charAt(index);
            if (c == '#' || Character.isWhitespace(c) || Character.isISOControl(c) || "()<>@,;:\\\"/[]?=".indexOf(c) != -1) {
                break;
            }
            index++;
        }
        return index;
    }

    // field text ends at a comment, a separator or a control character; '\' escapes one character
    private static int getMText(final String s, int index) {
        while (index < s.length()) {
            final char c = s.charAt(index);
            if (c == '#' || c == ';' || Character.isISOControl(c)) {
                return index;
            }
            if (c == '\\') {
                index++;
                if (index == s.length()) {
                    return index;
                }
            }
            index++;
        }
        return index;
    }
}
