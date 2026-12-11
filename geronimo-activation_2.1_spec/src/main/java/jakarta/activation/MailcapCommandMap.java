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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import jakarta.activation.spi.MailcapRegistryProvider;

import org.apache.geronimo.osgi.locator.ProviderLocator;

/**
 * A {@link CommandMap} backed by mailcap entries. The entries come from
 * several sources, searched in this order:
 * <ol>
 *   <li>entries added with {@link #addMailcap(String)}, or read from the
 *       file or stream passed to the constructor,</li>
 *   <li>{@code ${user.home}/.mailcap},</li>
 *   <li>{@code ${java.home}/conf/mailcap} (or {@code ${java.home}/lib/mailcap}
 *       if there is no {@code conf} file),</li>
 *   <li>every {@code META-INF/mailcap} resource on the class path,</li>
 *   <li>the {@code META-INF/mailcap.default} resource.</li>
 * </ol>
 * For a given MIME type and verb the first source that has a regular entry
 * wins; entries marked {@code x-java-fallback-entry=true} are only used when
 * no source has a regular one. Each source is parsed into a
 * {@link MailcapRegistry} created by the installed
 * {@link MailcapRegistryProvider}, or by the built-in one.
 */
public class MailcapCommandMap extends CommandMap {

    private static final String DEFAULT_PROVIDER = "org.apache.geronimo.specs.activation.registry.DefaultMailcapRegistryProvider";

    private final MailcapRegistryProvider provider;
    // the programmatic source, created on first use; searched first
    private MailcapRegistry programmatic;
    // the other sources, highest priority first
    private final List<MailcapRegistry> sources = new ArrayList<>();

    /**
     * Creates a command map reading the standard mailcap sources.
     */
    public MailcapCommandMap() {
        provider = FactoryFinder.find(MailcapRegistryProvider.class, DEFAULT_PROVIDER);

        final String userHome = property("user.home");
        if (userHome != null) {
            addFile(new File(userHome, ".mailcap"));
        }

        final String javaHome = property("java.home");
        if (javaHome != null) {
            final File conf = new File(javaHome, "conf" + File.separator + "mailcap");
            addFile(conf.exists() ? conf : new File(javaHome, "lib" + File.separator + "mailcap"));
        }

        ClassLoader loader = contextClassLoader();
        if (loader == null) {
            loader = MailcapCommandMap.class.getClassLoader();
        }
        if (loader != null) {
            try {
                final Enumeration<URL> resources = loader.getResources("META-INF/mailcap");
                while (resources.hasMoreElements()) {
                    addUrl(resources.nextElement());
                }
            } catch (final IOException | SecurityException e) {
                // no class path resources then
            }
        }

        final URL defaults = MailcapCommandMap.class.getResource("/META-INF/mailcap.default");
        if (defaults != null) {
            addUrl(defaults);
        }
    }

    /**
     * Creates a command map whose first source is the given mailcap file,
     * followed by the standard sources.
     *
     * @param fileName the path of a mailcap file
     * @throws IOException if the file cannot be read
     */
    public MailcapCommandMap(String fileName) throws IOException {
        this();
        programmatic = provider.getByFileName(fileName);
    }

    /**
     * Creates a command map whose first source is read from the given
     * stream, followed by the standard sources. Read errors are ignored.
     *
     * @param is mailcap content; it is not closed
     */
    public MailcapCommandMap(InputStream is) {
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

    private void add(final MailcapRegistry registry) {
        if (registry != null) {
            sources.add(registry);
        }
    }

    // all sources, highest priority first
    private List<MailcapRegistry> registries() {
        if (programmatic == null) {
            return sources;
        }
        final List<MailcapRegistry> all = new ArrayList<>(sources.size() + 1);
        all.add(programmatic);
        all.addAll(sources);
        return all;
    }

    /**
     * Adds entries to the programmatic source, which is searched before
     * all others.
     *
     * @param mail_cap one or more lines in mailcap format
     */
    public synchronized void addMailcap(String mail_cap) {
        if (programmatic == null) {
            programmatic = provider.getInMemory();
            if (programmatic == null) {
                throw new IllegalStateException(provider.getClass().getName() + " returned no in-memory MailcapRegistry");
            }
        }
        programmatic.appendToMailcap(mail_cap);
    }

    @Override
    public synchronized CommandInfo[] getPreferredCommands(String mimeType) {
        final String type = normalize(mimeType);
        final Map<String, CommandInfo> commands = new LinkedHashMap<>();
        for (final boolean fallback : new boolean[] { false, true }) {
            for (final MailcapRegistry registry : registries()) {
                final Map<String, List<String>> entries = list(registry, type, fallback);
                if (entries == null) {
                    continue;
                }
                for (final Map.Entry<String, List<String>> entry : entries.entrySet()) {
                    if (!commands.containsKey(entry.getKey()) && entry.getValue() != null && !entry.getValue().isEmpty()) {
                        commands.put(entry.getKey(), new CommandInfo(entry.getKey(), entry.getValue().get(0)));
                    }
                }
            }
        }
        return commands.values().toArray(new CommandInfo[0]);
    }

    @Override
    public synchronized CommandInfo[] getAllCommands(String mimeType) {
        final String type = normalize(mimeType);
        final List<CommandInfo> commands = new ArrayList<>();
        for (final boolean fallback : new boolean[] { false, true }) {
            for (final MailcapRegistry registry : registries()) {
                final Map<String, List<String>> entries = list(registry, type, fallback);
                if (entries == null) {
                    continue;
                }
                for (final Map.Entry<String, List<String>> entry : entries.entrySet()) {
                    if (entry.getValue() == null) {
                        continue;
                    }
                    for (final String className : entry.getValue()) {
                        commands.add(new CommandInfo(entry.getKey(), className));
                    }
                }
            }
        }
        return commands.toArray(new CommandInfo[0]);
    }

    @Override
    public synchronized CommandInfo getCommand(String mimeType, String cmdName) {
        if (cmdName == null) {
            return null;
        }
        final String type = normalize(mimeType);
        final String verb = cmdName.toLowerCase(Locale.ENGLISH);
        for (final boolean fallback : new boolean[] { false, true }) {
            for (final MailcapRegistry registry : registries()) {
                final String className = first(list(registry, type, fallback), verb);
                if (className != null) {
                    return new CommandInfo(verb, className);
                }
            }
        }
        return null;
    }

    @Override
    public synchronized DataContentHandler createDataContentHandler(String mimeType) {
        final String type = normalize(mimeType);
        for (final boolean fallback : new boolean[] { false, true }) {
            for (final MailcapRegistry registry : registries()) {
                final Map<String, List<String>> entries = list(registry, type, fallback);
                final List<String> classNames = entries == null ? null : entries.get("content-handler");
                if (classNames == null) {
                    continue;
                }
                for (final String className : classNames) {
                    final DataContentHandler handler = instantiate(className);
                    if (handler != null) {
                        return handler;
                    }
                }
            }
        }
        return null;
    }

    private DataContentHandler instantiate(final String className) {
        ClassLoader loader = contextClassLoader();
        if (loader == null) {
            loader = getClass().getClassLoader();
        }
        try {
            final Class<?> clazz = ProviderLocator.loadClass(className, getClass(), loader);
            final Object handler = clazz.getDeclaredConstructor().newInstance();
            return handler instanceof DataContentHandler ? (DataContentHandler) handler : null;
        } catch (final ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    /**
     * Returns all MIME types known to this command map.
     *
     * @return the MIME types, highest priority source first
     */
    @Override
    public synchronized String[] getMimeTypes() {
        final Set<String> types = new LinkedHashSet<>();
        for (final MailcapRegistry registry : registries()) {
            final String[] known = registry.getMimeTypes();
            if (known != null) {
                for (final String type : known) {
                    types.add(type);
                }
            }
        }
        return types.toArray(new String[0]);
    }

    /**
     * Returns the unparsed mailcap entries for a MIME type, including
     * non-Java commands.
     *
     * @param mimeType the MIME type
     * @return the entries of all sources, highest priority first; empty if there are none
     */
    public synchronized String[] getNativeCommands(String mimeType) {
        final String type = normalize(mimeType);
        final List<String> commands = new ArrayList<>();
        for (final MailcapRegistry registry : registries()) {
            final String[] entries = registry.getNativeCommands(type);
            if (entries != null) {
                for (final String entry : entries) {
                    commands.add(entry);
                }
            }
        }
        return commands.toArray(new String[0]);
    }

    private static Map<String, List<String>> list(final MailcapRegistry registry, final String type, final boolean fallback) {
        return fallback ? registry.getMailcapFallbackList(type) : registry.getMailcapList(type);
    }

    private static String first(final Map<String, List<String>> entries, final String verb) {
        if (entries == null) {
            return null;
        }
        final List<String> classNames = entries.get(verb);
        return classNames == null || classNames.isEmpty() ? null : classNames.get(0);
    }

    // lower case, without parameters
    private static String normalize(final String mimeType) {
        if (mimeType == null) {
            return null;
        }
        final int parameters = mimeType.indexOf(';');
        final String type = parameters == -1 ? mimeType : mimeType.substring(0, parameters);
        return type.trim().toLowerCase(Locale.ENGLISH);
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
