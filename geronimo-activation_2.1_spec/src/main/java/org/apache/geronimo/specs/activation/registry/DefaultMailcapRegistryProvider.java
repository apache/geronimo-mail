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

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import jakarta.activation.MailcapRegistry;
import jakarta.activation.spi.MailcapRegistryProvider;

/**
 * The built-in {@link MailcapRegistryProvider}, used when no other provider
 * is installed. Sources are read as ISO-8859-1, which accepts any byte.
 */
public class DefaultMailcapRegistryProvider implements MailcapRegistryProvider {

    @Override
    public MailcapRegistry getByFileName(final String name) throws IOException {
        // FileInputStream reports a missing file as FileNotFoundException, as callers expect
        try (Reader reader = new InputStreamReader(new FileInputStream(name), StandardCharsets.ISO_8859_1)) {
            return new MailcapTable(reader);
        }
    }

    @Override
    public MailcapRegistry getByInputStream(final InputStream inputStream) throws IOException {
        return new MailcapTable(new InputStreamReader(inputStream, StandardCharsets.ISO_8859_1));
    }

    @Override
    public MailcapRegistry getInMemory() {
        return new MailcapTable();
    }
}
