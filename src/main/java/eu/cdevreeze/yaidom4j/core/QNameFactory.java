/*
 * Copyright 2024-2026 Chris de Vreeze
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package eu.cdevreeze.yaidom4j.core;

import javax.xml.namespace.QName;

/**
 * Service interface for creating {@link QName} instances. The purpose of this service interface is the
 * possible prevention of the creation of tons of equal {@link QName} instances.
 * <p>
 * Typically, there are 0 or 1 providers of this service. If there is not any, the fallback implementation
 * {@code QNameFactory.FallbackQNameFactory} should be used.
 *
 * @author Chris de Vreeze
 */
public interface QNameFactory {

    /**
     * Equivalent to {@code new QName(namespaceURI, localPart, prefix)}, but potentially preventing new {@link QName} object creation.
     */
    QName qname(String namespaceURI, String localPart, String prefix);

    /**
     * Equivalent to {@code new QName(namespaceURI, localPart)}, but potentially preventing new {@link QName} object creation.
     */
    QName qname(String namespaceURI, String localPart);

    /**
     * Equivalent to {@code new QName(localPart)}, but potentially preventing new {@link QName} object creation.
     */
    QName qname(String localPart);

    final class FallbackQNameFactory implements QNameFactory {

        @Override
        public QName qname(String namespaceURI, String localPart, String prefix) {
            return new QName(namespaceURI, localPart, prefix);
        }

        @Override
        public QName qname(String namespaceURI, String localPart) {
            return new QName(namespaceURI, localPart);
        }

        @Override
        public QName qname(String localPart) {
            return new QName(localPart);
        }
    }
}
