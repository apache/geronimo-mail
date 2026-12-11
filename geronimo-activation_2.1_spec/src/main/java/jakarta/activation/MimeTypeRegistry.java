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

/**
 * A source of extension to MIME type mappings, such as one parsed
 * {@code mime.types} file. {@link MimetypesFileTypeMap} consults a list of
 * registries in priority order; registries are created by a
 * {@link jakarta.activation.spi.MimeTypeRegistryProvider}.
 *
 * @since 2.1
 */
public interface MimeTypeRegistry {

    /**
     * Looks up the entry for a file name extension.
     *
     * @param file_ext the extension without the leading dot
     * @return the entry, or {@code null} if this registry has none for the extension
     */
    MimeTypeEntry getMimeTypeEntry(String file_ext);

    /**
     * Looks up the MIME type for a file name extension. The default
     * implementation uses {@link #getMimeTypeEntry(String)}.
     *
     * @param file_ext the extension without the leading dot
     * @return the MIME type, or {@code null} if this registry has none for the extension
     */
    default String getMIMETypeString(String file_ext) {
        MimeTypeEntry entry = getMimeTypeEntry(file_ext);
        return entry == null ? null : entry.getMIMEType();
    }

    /**
     * Adds entries to this registry.
     *
     * @param mime_types one or more lines in {@code mime.types} format
     */
    void appendToRegistry(String mime_types);
}
