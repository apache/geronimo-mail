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

import java.util.List;
import java.util.Map;

/**
 * A source of mailcap entries, such as one parsed mailcap file.
 * {@link MailcapCommandMap} consults a list of registries in priority order;
 * registries are created by a {@link jakarta.activation.spi.MailcapRegistryProvider}.
 * <p>
 * The maps returned by the lookup methods are keyed by command verb (for
 * example {@code view} or {@code content-handler}); each value lists the
 * names of the classes registered for that verb, most preferred first. A
 * lookup covers the entries for the exact MIME type followed by the
 * entries registered for the wildcard type of its primary type
 * ({@code text/*} for {@code text/plain}).
 *
 * @since 2.1
 */
public interface MailcapRegistry {

    /**
     * Returns the regular (non-fallback) commands for a MIME type.
     *
     * @param mime_type the MIME type, without parameters
     * @return the commands by verb, or {@code null} if this registry has none
     */
    Map<String, List<String>> getMailcapList(String mime_type);

    /**
     * Returns the commands for a MIME type that are marked as fallback
     * entries ({@code x-java-fallback-entry=true}). They are used only when
     * no regular entry provides a command.
     *
     * @param mime_type the MIME type, without parameters
     * @return the fallback commands by verb, or {@code null} if this registry has none
     */
    Map<String, List<String>> getMailcapFallbackList(String mime_type);

    /**
     * @return all MIME types this registry has entries for
     */
    String[] getMimeTypes();

    /**
     * Returns the entries for a MIME type as they were written in the
     * mailcap source, including any non-Java commands.
     *
     * @param mime_type the MIME type
     * @return the raw entries; empty if there are none
     */
    String[] getNativeCommands(String mime_type);

    /**
     * Adds entries to this registry.
     *
     * @param mail_cap one or more lines in mailcap format
     */
    void appendToMailcap(String mail_cap);
}
