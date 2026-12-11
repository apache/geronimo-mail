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

package jakarta.activation.spi;

import java.io.IOException;
import java.io.InputStream;

import jakarta.activation.MimeTypeRegistry;

/**
 * Service provider interface creating the {@link MimeTypeRegistry} instances used by
 * {@link jakarta.activation.MimetypesFileTypeMap}. Implementations are found through
 * {@link java.util.ServiceLoader}; if none is installed the built-in
 * implementation of this API jar is used.
 *
 * @since 2.1
 */
public interface MimeTypeRegistryProvider {

    /**
     * Creates a registry from a mime.types file.
     *
     * @param name the path of the file
     * @return the registry
     * @throws IOException if the file cannot be read
     */
    MimeTypeRegistry getByFileName(String name) throws IOException;

    /**
     * Creates a registry from mime.types content.
     *
     * @param inputStream the content; it is not closed
     * @return the registry
     * @throws IOException if the content cannot be read
     */
    MimeTypeRegistry getByInputStream(InputStream inputStream) throws IOException;

    /**
     * Creates an empty registry, to be filled programmatically.
     *
     * @return the registry
     */
    MimeTypeRegistry getInMemory();
}
