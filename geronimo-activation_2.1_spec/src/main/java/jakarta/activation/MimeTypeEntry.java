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
 * One mapping of a file name extension to a MIME type, as held by a
 * {@link MimeTypeRegistry}.
 *
 * @since 2.1
 */
public class MimeTypeEntry {

    private final String type;
    private final String extension;

    /**
     * Creates an entry.
     *
     * @param mime_type the MIME type, e.g. {@code text/html}
     * @param file_ext  the file name extension without the leading dot, e.g. {@code html}
     */
    public MimeTypeEntry(String mime_type, String file_ext) {
        this.type = mime_type;
        this.extension = file_ext;
    }

    /**
     * @return the MIME type of this entry
     */
    public String getMIMEType() {
        return type;
    }

    /**
     * @return the file name extension of this entry
     */
    public String getFileExtension() {
        return extension;
    }

    /**
     * @return a description of this entry, for diagnostics
     */
    @Override
    public String toString() {
        return "MimeTypeEntry[" + type + ", " + extension + "]";
    }
}
