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

package eu.cdevreeze.yaidom4j.test.misc;

import eu.cdevreeze.yaidom4j.core.NamespaceScope;
import eu.cdevreeze.yaidom4j.core.QNameFactory;
import eu.cdevreeze.yaidom4j.dom.*;
import eu.cdevreeze.yaidom4j.io.DocumentParsers;
import eu.cdevreeze.yaidom4j.io.DocumentPrinters;
import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.namespace.QName;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.logging.Logger;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Large file base64 decoding/encoding test, that happens to be an XML file.
 * The test also tests processing of base64 encoded XML as element text content.
 * <p>
 * This is not a unit test.
 *
 * @author Chris de Vreeze
 */
class Base64LargeXmlTests {

    private static final Logger logger = Logger.getLogger(Base64LargeXmlTests.class.getName());

    private static final QNameFactory qnameFactory = new MyQNameFactory();

    @Test
    void testProcessingOfBase64EncodedXml() throws URISyntaxException, IOException {
        URI xmlUri = Objects.requireNonNull(Base64LargeXmlTests.class.getResource("/orders.xml")).toURI();

        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        logger.info("Heap memory usage: " + memoryMXBean.getHeapMemoryUsage());

        String xmlString = Files.readString(Path.of(xmlUri), UTF_8);

        // It's a big file
        assertTrue(xmlString.length() > 5_000_000);

        Base64.Encoder encoder = Base64.getMimeEncoder();
        byte[] base64EncodedXml = encoder.encode(xmlString.getBytes(UTF_8));

        String base64EncodedXmlAsString = new String(base64EncodedXml, UTF_8);

        System.out.println();
        System.out.println("First 1000 base64 encoded bytes:");
        String firstEncodedChars = base64EncodedXmlAsString.substring(0, 1000);
        System.out.println(firstEncodedChars);

        // MIME encoded, with multiple lines each having less than 100 characters
        assertTrue(firstEncodedChars.lines().count() >= 10L);

        Base64.Decoder decoder = Base64.getMimeDecoder();
        String xmlString2 = new String(decoder.decode(base64EncodedXml), UTF_8);

        // Round tripping of base64 encoding and decoding returns the same (XML) string
        assertEquals(xmlString, xmlString2);

        Document doc = DocumentParsers.builder().removingInterElementWhitespace().qNameFactory(qnameFactory).build()
                .parse(new InputSource(new ByteArrayInputStream(xmlString.getBytes(UTF_8))));

        logger.info("Heap memory usage (after parsing): " + memoryMXBean.getHeapMemoryUsage());

        // The parsed base64 decoded XML indeed has quite a lot of element nodes
        long numberOfElements = doc.documentElement().descendantOrSelfElementStream().count();
        assertTrue(numberOfElements >= 150_000L);
        assertFalse(numberOfElements >= 1_000_000L);

        logger.info("Heap memory usage (after querying): " + memoryMXBean.getHeapMemoryUsage());
    }

    @Test
    void testProcessingOfBase64EncodedXmlAttribute() throws URISyntaxException, IOException {
        URI xmlUri = Objects.requireNonNull(Base64LargeXmlTests.class.getResource("/orders.xml")).toURI();

        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        logger.info("Heap memory usage: " + memoryMXBean.getHeapMemoryUsage());

        String xmlString = Files.readString(Path.of(xmlUri), UTF_8);

        Document doc = DocumentParsers.builder().removingInterElementWhitespace().qNameFactory(qnameFactory).build()
                .parse(new InputSource(new ByteArrayInputStream(xmlString.getBytes(UTF_8))));

        logger.info("Heap memory usage (after parsing): " + memoryMXBean.getHeapMemoryUsage());

        Base64.Encoder encoder = Base64.getMimeEncoder();
        byte[] base64EncodedXml = encoder.encode(xmlString.getBytes(UTF_8));
        String base64EncodedXmlAsString = new String(base64EncodedXml, UTF_8);

        // Create an XML document containing the base64 encoded XML string as element content

        NamespaceScope nsScope = doc.documentElement().namespaceScope();
        String ns = doc.documentElement().elementName().getNamespaceURI();
        String prefix = doc.documentElement().elementName().getPrefix();

        GreenNodes.Element rootElem = createWrapperElementTree(base64EncodedXmlAsString, nsScope, ns, prefix);

        String wrapperXmlString = DocumentPrinters.instance().print(Element.of(rootElem));

        Document wrapperDoc = DocumentParsers.builder().removingInterElementWhitespace().qNameFactory(qnameFactory).build()
                .parse(new InputSource(new ByteArrayInputStream(wrapperXmlString.getBytes(UTF_8))));

        logger.info("Heap memory usage (after parsing): " + memoryMXBean.getHeapMemoryUsage());

        System.out.println();
        System.out.println("The wrapper document, without the base64 encoded string holding XML itself:");
        System.out.println(
                DocumentPrinters.instance().print(
                        new Document(
                                new GreenNodes.Document(
                                        Optional.empty(),
                                        List.of(
                                                DocBuilder.of(wrapperDoc.greenTreeNode()).documentElement().transformDescendantElements(
                                                        e -> e.withChildren(
                                                                e.children()
                                                                        .stream()
                                                                        .filter(n -> !(n instanceof TextBuilder))
                                                                        .toList()
                                                        )
                                                ).build()
                                        )
                                )
                        )
                )
        );

        // Extracting the same XML as the original, step by step

        Element childElem = wrapperDoc.documentElement().childElementStream().findFirst().orElseThrow();

        Base64.Decoder decoder = Base64.getMimeDecoder();

        String childElemTextContent = childElem.text();
        byte[] base64DecodedChildElemTextContent = decoder.decode(childElemTextContent.getBytes(UTF_8));

        Document nestedDoc = DocumentParsers.builder().removingInterElementWhitespace().qNameFactory(qnameFactory).build()
                .parse(new InputSource(new ByteArrayInputStream(base64DecodedChildElemTextContent)));

        logger.info("Heap memory usage (after parsing): " + memoryMXBean.getHeapMemoryUsage());

        // We should get the original XML again, so at the very least the root element names must match
        assertEquals(doc.documentElement().elementName(), nestedDoc.documentElement().elementName());

        // Hopefully we have equivalent XML again
        assertEquals(doc.documentElement().greenTreeNode().toGreenClarkNode(), nestedDoc.documentElement().greenTreeNode().toGreenClarkNode());
    }

    private static GreenNodes.Element createWrapperElementTree(String childElementText, NamespaceScope nsScope, String ns, String prefix) {
        return new GreenNodes.Element(
                new QName(ns, "dummyRoot", prefix),
                Map.of(),
                nsScope,
                List.of(
                        new GreenNodes.Element(
                                new QName(ns, "dummyChild", prefix),
                                Map.of(),
                                nsScope,
                                List.of(new GreenNodes.Text(childElementText))
                        )
                )
        );
    }

    private static final class MyQNameFactory implements QNameFactory {

        private static final Map<String, Map<String, QName>> KNOWN_QNAMES = Map.of(
                XMLConstants.DEFAULT_NS_PREFIX, Map.ofEntries(
                        Map.entry("T", new QName("T")),
                        Map.entry("O_ORDERKEY", new QName("O_ORDERKEY")),
                        Map.entry("O_CUSTKEY", new QName("O_CUSTKEY")),
                        Map.entry("O_ORDERSTATUS", new QName("O_ORDERSTATUS")),
                        Map.entry("O_TOTALPRICE", new QName("O_TOTALPRICE")),
                        Map.entry("O_ORDERDATE", new QName("O_ORDERDATE")),
                        Map.entry("O_ORDER-PRIORITY", new QName("O_ORDER-PRIORITY")),
                        Map.entry("O_CLERK", new QName("O_CLERK")),
                        Map.entry("O_SHIP-PRIORITY", new QName("O_SHIP-PRIORITY")),
                        Map.entry("O_COMMENT", new QName("O_COMMENT")),
                        Map.entry("table", new QName("table"))
                )
        );

        @Override
        public QName qname(String namespaceURI, String localPart, String prefix) {
            return Optional.ofNullable(KNOWN_QNAMES.get(namespaceURI))
                    .flatMap(m -> Optional.ofNullable(m.get(localPart)))
                    .orElse(new QName(namespaceURI, localPart, prefix));
        }

        @Override
        public QName qname(String namespaceURI, String localPart) {
            return qname(namespaceURI, localPart, XMLConstants.DEFAULT_NS_PREFIX);
        }

        @Override
        public QName qname(String localPart) {
            return qname(XMLConstants.NULL_NS_URI, localPart, XMLConstants.DEFAULT_NS_PREFIX);
        }
    }
}
