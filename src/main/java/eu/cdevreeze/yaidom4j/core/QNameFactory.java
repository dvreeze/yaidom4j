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

import javax.xml.XMLConstants;
import javax.xml.namespace.QName;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import static java.util.stream.Collectors.*;

/**
 * Strategy interface for creating {@link QName} instances. The purpose of this interface is the
 * potential prevention of the creation of tons of equal {@link QName} instances.
 * <p>
 * The fallback implementation that performs simple {@link QName} constructor calls is {@link QNameFactory.FallbackQNameFactory}.
 *
 * @author Chris de Vreeze
 */
public interface QNameFactory {

    /**
     * Equivalent to {@code new QName(namespaceURI, localPart, prefix)}, but potentially preventing new {@link QName} object creation.
     * The returned {@link QName} must have the given namespace URI and local part. It may or may not have the
     * given prefix, depending on the {@link QNameFactory} implementation.
     */
    QName qname(String namespaceURI, String localPart, String prefix);

    /**
     * Equivalent to {@code new QName(namespaceURI, localPart)}, but potentially preventing new {@link QName} object creation.
     * The returned {@link QName} must have the given namespace URI and local part. It may or may not have the
     * given "empty" prefix, depending on the {@link QNameFactory} implementation.
     */
    QName qname(String namespaceURI, String localPart);

    /**
     * Equivalent to {@code new QName(localPart)}, but potentially preventing new {@link QName} object creation.
     */
    QName qname(String localPart);

    /**
     * Fallback {@link QNameFactory} implementation that creates {@link QName} instances through constructor
     * calls. Obviously this fallback implementation does nothing to reduce the creation of equal but different
     * {@link QName} instances.
     */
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

    /**
     * Naive {@link QNameFactory} implementation that uses a nested {@link ConcurrentMap}
     * as poor man's cache of {@link QName} instances. For example, the cache has no eviction strategy,
     * and may lead to memory leaks. The nested {@link ConcurrentMap} cache maps namespace URIs to
     * a {@link ConcurrentMap} that maps local parts to {@link QName} instances.
     */
    final class NaiveQNameFactory implements QNameFactory {

        private final ConcurrentMap<String, ConcurrentMap<String, QName>> cache;

        public NaiveQNameFactory(ConcurrentMap<String, ConcurrentMap<String, QName>> cache) {
            this.cache = cache;
        }

        public static NaiveQNameFactory create(ConcurrentMap<String, ConcurrentMap<String, QName>> cache) {
            return new NaiveQNameFactory(cache);
        }

        public static NaiveQNameFactory create() {
            return create(new ConcurrentHashMap<>());
        }

        public ConcurrentMap<String, ConcurrentMap<String, QName>> cache() {
            return cache;
        }

        public void clear() {
            cache.clear();
        }

        @Override
        public QName qname(String namespaceURI, String localPart, String prefix) {
            ConcurrentMap<String, QName> namesByLocalPart = cache.get(namespaceURI);

            if (namesByLocalPart == null) {
                cache.putIfAbsent(namespaceURI, new ConcurrentHashMap<>());
                cache.get(namespaceURI).putIfAbsent(localPart, new QName(namespaceURI, localPart, prefix));
                return cache.get(namespaceURI).get(localPart);
            } else {
                QName qname = namesByLocalPart.get(localPart);

                if (qname == null) {
                    namesByLocalPart.putIfAbsent(localPart, new QName(namespaceURI, localPart, prefix));
                    return namesByLocalPart.get(localPart);
                } else {
                    return !qname.getPrefix().equals(prefix) ? new QName(namespaceURI, localPart, prefix) : qname;
                }
            }
        }

        @Override
        public QName qname(String namespaceURI, String localPart) {
            return qname(namespaceURI, localPart, XMLConstants.DEFAULT_NS_PREFIX);
        }

        @Override
        public QName qname(String localPart) {
            return qname(XMLConstants.DEFAULT_NS_PREFIX, localPart, XMLConstants.DEFAULT_NS_PREFIX);
        }
    }

    /**
     * {@link QNameFactory} backed by a read-only cache, mapping namespace URIs to mappings from
     * local parts to {@link QName} instances.
     */
    record QNameFactoryUsingReadOnlyCache(Map<String, Map<String, QName>> cache) implements QNameFactory {

        public QNameFactoryUsingReadOnlyCache {
            cache = Map.copyOf(
                    cache.entrySet()
                            .stream()
                            .map(kv -> Map.entry(kv.getKey(), Map.copyOf(kv.getValue())))
                            .collect(toMap(Map.Entry::getKey, Map.Entry::getValue))
            );
        }

        @Override
        public QName qname(String namespaceURI, String localPart, String prefix) {
            QName rawResult = cache.getOrDefault(prefix, Map.of())
                    .getOrDefault(namespaceURI, new QName(namespaceURI, localPart, prefix));
            return rawResult.getPrefix().equals(prefix) ? rawResult : new QName(namespaceURI, localPart, prefix);
        }

        @Override
        public QName qname(String namespaceURI, String localPart) {
            return qname(namespaceURI, localPart, XMLConstants.DEFAULT_NS_PREFIX);
        }

        @Override
        public QName qname(String localPart) {
            return qname(XMLConstants.DEFAULT_NS_PREFIX, localPart, XMLConstants.DEFAULT_NS_PREFIX);
        }

        public static QNameFactoryUsingReadOnlyCache from(List<QName> names) {
            Map<String, Map<String, QName>> cache = names.stream()
                    .collect(
                            groupingBy(
                                    QName::getNamespaceURI,
                                    groupingBy(
                                            QName::getLocalPart,
                                            collectingAndThen(toList(), List::getFirst)
                                    )
                            )
                    );
            return new QNameFactoryUsingReadOnlyCache(cache);
        }
    }
}
