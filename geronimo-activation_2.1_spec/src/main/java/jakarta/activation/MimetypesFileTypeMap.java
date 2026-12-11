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

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

import jakarta.activation.spi.MimeTypeRegistryProvider;

/**
 * A {@link FileTypeMap} that derives a MIME type from the file name
 * extension, using {@code mime.types} entries. The entries come from
 * several sources, searched in this order:
 * <ol>
 *   <li>entries added with {@link #addMimeTypes(String)}, or read from the
 *       file or stream passed to the constructor,</li>
 *   <li>{@code ${user.home}/.mime.types},</li>
 *   <li>{@code ${java.home}/conf/mime.types} (or
 *       {@code ${java.home}/lib/mime.types} if there is no {@code conf} file),</li>
 *   <li>every {@code META-INF/mime.types} resource on the class path,</li>
 *   <li>the {@code META-INF/mimetypes.default} resource.</li>
 * </ol>
 * The first source that knows the extension decides; for unknown
 * extensions the type is {@code application/octet-stream}. Each source is
 * parsed into a {@link MimeTypeRegistry} created by the installed
 * {@link MimeTypeRegistryProvider}, or by the built-in one.
 */
public class MimetypesFileTypeMap extends FileTypeMap {

    private static final String DEFAULT_TYPE = "application/octet-stream";
    private static final String DEFAULT_PROVIDER = "org.apache.geronimo.specs.activation.registry.DefaultMimeTypeRegistryProvider";

    private final MimeTypeRegistryProvider provider;
    // the programmatic source, created on first use; searched first
    private MimeTypeRegistry programmatic;
    // the other sources, highest priority first
    private final List<MimeTypeRegistry> sources = new ArrayList<>();

    /**
     * Creates a map reading the standard {@code mime.types} sources.
     */
    public MimetypesFileTypeMap() {
        provider = FactoryFinder.find(MimeTypeRegistryProvider.class, DEFAULT_PROVIDER);

        final String userHome = property("user.home");
        if (userHome != null) {
            addFile(new File(userHome, ".mime.types"));
        }

        final String javaHome = property("java.home");
        if (javaHome != null) {
            final File conf = new File(javaHome, "conf" + File.separator + "mime.types");
            addFile(conf.exists() ? conf : new File(javaHome, "lib" + File.separator + "mime.types"));
        }

        ClassLoader loader = contextClassLoader();
        if (loader == null) {
            loader = MimetypesFileTypeMap.class.getClassLoader();
        }
        if (loader != null) {
            try {
                final Enumeration<URL> resources = loader.getResources("META-INF/mime.types");
                while (resources.hasMoreElements()) {
                    addUrl(resources.nextElement());
                }
            } catch (final IOException | SecurityException e) {
                // no class path resources then
            }
        }

        final URL defaults = MimetypesFileTypeMap.class.getResource("/META-INF/mimetypes.default");
        if (defaults != null) {
            addUrl(defaults);
        }
    }

    /**
     * Creates a map whose first source is the given {@code mime.types}
     * file, followed by the standard sources.
     *
     * @param mimeTypeFileName the path of a {@code mime.types} file
     * @throws IOException if the file cannot be read
     */
    public MimetypesFileTypeMap(String mimeTypeFileName) throws IOException {
        this();
        programmatic = provider.getByFileName(mimeTypeFileName);
    }

    /**
     * Creates a map whose first source is read from the given stream,
     * followed by the standard sources. Read errors are ignored.
     *
     * @param is {@code mime.types} content; it is not closed
     */
    public MimetypesFileTypeMap(InputStream is) {
        this();
        try {
            programmatic = provider.getByInputStream(is);
        } catch (final IOException e) {
            // the signature leaves no way to report this
        }
    }

    private void addFile(final File file) {
        try {
            if (file.isFile()) {
                add(provider.getByFileName(file.getPath()));
            }
        } catch (final IOException | SecurityException e) {
            // an unreadable source is skipped
        }
    }

    private void addUrl(final URL url) {
        try (InputStream in = url.openStream()) {
            add(provider.getByInputStream(in));
        } catch (final IOException | SecurityException e) {
            // an unreadable source is skipped
        }
    }

    private void add(final MimeTypeRegistry registry) {
        if (registry != null) {
            sources.add(registry);
        }
    }

    /**
     * Adds entries to the programmatic source, which is searched before
     * all others.
     *
     * @param mime_types one or more lines in {@code mime.types} format
     */
    public synchronized void addMimeTypes(String mime_types) {
        if (programmatic == null) {
            programmatic = provider.getInMemory();
            if (programmatic == null) {
                throw new IllegalStateException(provider.getClass().getName() + " returned no in-memory MimeTypeRegistry");
            }
        }
        programmatic.appendToRegistry(mime_types);
    }

    @Override
    public String getContentType(File f) {
        return getContentType(f.getName());
    }

    @Override
    public synchronized String getContentType(String filename) {
        final int dot = filename.lastIndexOf('.');
        if (dot == -1 || dot == filename.length() - 1) {
            return DEFAULT_TYPE;
        }
        final String extension = filename.substring(dot + 1);
        if (programmatic != null) {
            final String type = programmatic.getMIMETypeString(extension);
            if (type != null) {
                return type;
            }
        }
        for (final MimeTypeRegistry registry : sources) {
            final String type = registry.getMIMETypeString(extension);
            if (type != null) {
                return type;
            }
        }
        return DEFAULT_TYPE;
    }

    private static String property(final String name) {
        try {
            return System.getProperty(name);
        } catch (final SecurityException e) {
            return null;
        }
    }

    private static ClassLoader contextClassLoader() {
        try {
            return Thread.currentThread().getContextClassLoader();
        } catch (final SecurityException e) {
            return null;
        }
    }
}
