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
import java.io.StringReader;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;

import jakarta.activation.MimeTypeEntry;
import jakarta.activation.MimeTypeRegistry;

/**
 * The built-in {@link MimeTypeRegistry}: the entries of one
 * {@code mime.types} source. Each line holds a MIME type followed by the
 * file name extensions mapped to it; {@code #} starts a comment. The
 * Netscape style {@code type=<mime type> exts=<ext>,<ext>} is accepted too.
 */
public class MimeTypeTable implements MimeTypeRegistry {

    private final Map<String, MimeTypeEntry> entries = new HashMap<>();

    public MimeTypeTable() {
    }

    /**
     * Reads every line of {@code reader} into this table. The reader is not closed.
     */
    public MimeTypeTable(final Reader reader) throws IOException {
        load(reader);
    }

    final void load(final Reader reader) throws IOException {
        final BufferedReader lines = new BufferedReader(reader);
        String line;
        while ((line = lines.readLine()) != null) {
            addLine(line);
        }
    }

    @Override
    public synchronized MimeTypeEntry getMimeTypeEntry(final String file_ext) {
        return file_ext == null ? null : entries.get(file_ext);
    }

    @Override
    public synchronized void appendToRegistry(final String mime_types) {
        if (mime_types == null) {
            return;
        }
        try {
            load(new StringReader(mime_types));
        } catch (final IOException cannotHappen) {
            // reading from a String
        }
    }

    private void addLine(String line) {
        final int comment = line.indexOf('#');
        if (comment != -1) {
            line = line.substring(0, comment);
        }
        line = line.trim();
        if (line.isEmpty()) {
            return;
        }
        if (line.contains("=")) {
            addNetscapeLine(line);
            return;
        }
        final StringTokenizer tokens = new StringTokenizer(line);
        final String type = tokens.nextToken();
        while (tokens.hasMoreTokens()) {
            final String extension = tokens.nextToken();
            entries.put(extension, new MimeTypeEntry(type, extension));
        }
    }

    // type=application/x-foo exts=foo,bar desc="..."
    private void addNetscapeLine(final String line) {
        String type = null;
        String extensions = null;
        final StringTokenizer tokens = new StringTokenizer(line);
        while (tokens.hasMoreTokens()) {
            final String token = tokens.nextToken();
            final int equals = token.indexOf('=');
            if (equals == -1) {
                continue;
            }
            final String name = token.substring(0, equals);
            final String value = unquote(token.substring(equals + 1));
            if (name.equalsIgnoreCase("type")) {
                type = value;
            } else if (name.equalsIgnoreCase("exts")) {
                extensions = value;
            }
        }
        if (type == null || extensions == null) {
            return;
        }
        final StringTokenizer list = new StringTokenizer(extensions, ",");
        while (list.hasMoreTokens()) {
            final String extension = list.nextToken().trim();
            if (!extension.isEmpty()) {
                entries.put(extension, new MimeTypeEntry(type, extension));
            }
        }
    }

    private static String unquote(final String value) {
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }
}
