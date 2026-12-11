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

import java.util.Iterator;
import java.util.ServiceLoader;

import org.apache.geronimo.osgi.locator.ProviderLocator;

/**
 * Locates the registry providers used by {@link MailcapCommandMap} and
 * {@link MimetypesFileTypeMap}. The lookup order is:
 * <ol>
 *   <li>a system property named after the provider interface, holding the
 *       implementation class name,</li>
 *   <li>{@link ServiceLoader}, with the thread context class loader and then
 *       the class loader of this API,</li>
 *   <li>the OSGi service registry, through the Geronimo provider locator,</li>
 *   <li>the implementation built into this jar.</li>
 * </ol>
 * The built-in implementation is deliberately not registered as a service,
 * so that any other installed provider takes precedence over it.
 */
final class FactoryFinder {

    private FactoryFinder() {
    }

    static <T> T find(final Class<T> factoryClass, final String defaultImplementation) {
        final String className = getSystemProperty(factoryClass.getName());
        if (className != null) {
            final T result = newInstance(className, factoryClass);
            if (result != null) {
                return result;
            }
        }

        final ClassLoader contextLoader = getContextClassLoader();
        if (contextLoader != null) {
            final T result = fromServiceLoader(factoryClass, contextLoader);
            if (result != null) {
                return result;
            }
        }
        final ClassLoader apiLoader = factoryClass.getClassLoader();
        if (apiLoader != null && apiLoader != contextLoader) {
            final T result = fromServiceLoader(factoryClass, apiLoader);
            if (result != null) {
                return result;
            }
        }

        final T osgi = fromOsgi(factoryClass);
        if (osgi != null) {
            return osgi;
        }

        final T result = newInstance(defaultImplementation, factoryClass);
        if (result == null) {
            throw new IllegalStateException("No provider of " + factoryClass.getName() + " was found");
        }
        return result;
    }

    private static <T> T fromServiceLoader(final Class<T> factoryClass, final ClassLoader loader) {
        try {
            final Iterator<T> iterator = ServiceLoader.load(factoryClass, loader).iterator();
            while (iterator.hasNext()) {
                try {
                    return iterator.next();
                } catch (final java.util.ServiceConfigurationError broken) {
                    // skip a provider that cannot be loaded and try the next one
                }
            }
        } catch (final Throwable t) {
            // e.g. a ServiceConfigurationError while reading the configuration files
        }
        return null;
    }

    private static <T> T fromOsgi(final Class<T> factoryClass) {
        try {
            final Object service = ProviderLocator.getService(factoryClass.getName(), FactoryFinder.class, null);
            return factoryClass.isInstance(service) ? factoryClass.cast(service) : null;
        } catch (final Throwable t) {
            // no OSGi framework around, or the locator could not answer
            return null;
        }
    }

    private static <T> T newInstance(final String className, final Class<T> factoryClass) {
        final ClassLoader[] loaders = { getContextClassLoader(), factoryClass.getClassLoader() };
        for (final ClassLoader loader : loaders) {
            try {
                final Class<?> clazz = Class.forName(className, false, loader);
                return clazz.asSubclass(factoryClass).getConstructor().newInstance();
            } catch (final ClassNotFoundException | ClassCastException e) {
                // try the next class loader
            } catch (final ReflectiveOperationException | LinkageError e) {
                return null;
            }
        }
        return null;
    }

    private static ClassLoader getContextClassLoader() {
        try {
            return Thread.currentThread().getContextClassLoader();
        } catch (final SecurityException e) {
            return null;
        }
    }

    private static String getSystemProperty(final String name) {
        try {
            return System.getProperty(name);
        } catch (final SecurityException e) {
            return null;
        }
    }
}
