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

package eu.cdevreeze.yaidom4j.test.misc.xbrltaxonomyexamples;

import module java.base;
import module java.xml;
import eu.cdevreeze.yaidom4j.core.QNameFactory;
import eu.cdevreeze.yaidom4j.dom.Document;
import eu.cdevreeze.yaidom4j.dom.GreenNodes;
import eu.cdevreeze.yaidom4j.dom.NodeBuilder;
import eu.cdevreeze.yaidom4j.io.DocumentParser;
import eu.cdevreeze.yaidom4j.io.DocumentParsers;
import eu.cdevreeze.yaidom4j.io.DocumentPrinters;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.util.logging.Logger;

import static eu.cdevreeze.yaidom4j.dom.NodeBuilder.elem;
import static eu.cdevreeze.yaidom4j.queryapi.ElementPredicates.*;
import static java.util.stream.Collectors.toUnmodifiableMap;

/**
 * Tests for finding XBRL concepts in a large XBRL taxonomy. This shows a good use case for yaidom4j.
 * <p>
 * To run the tests, first navigate to page
 * <a href="https://www.sbr-nl.nl/werken-met-sbr/taxonomie/documentatie-nederlandse-taxonomie?organisatie=490">Dutch Taxonomy</a>
 * in a browser, and download file "NT21_20261217 (SBR Light)". Copy the ZIP file to "/src/test/resources/taxonomy",
 * unzip the file, and remove the ZIP file. Warning: this test will take a while to run, and needs a lot of heap memory.
 * <p>
 * With command "tree --du -h" we can see that the taxonomy takes up 2.3G (in 34601 files, in 70 directories).
 *
 * @author Chris de Vreeze
 */
class FindingXbrlConceptsTests {

    public record SchemaConcepts(URI schemaDocUri, List<QName> concreteConcepts) {

        public GreenNodes.Element toXml() {
            return elem("schema")
                    .plusAttribute(qnameFactory.qname("uri"), schemaDocUri.toString())
                    .plusChildren(
                            concreteConcepts.stream()
                                    .map(concept -> elem("concept").withText(concept.toString()))
                                    .map(NodeBuilder::asCanBeChildBuilder)
                                    .toList()
                    ).build();
        }
    }

    private static final String XSD_NS = XMLConstants.W3C_XML_SCHEMA_NS_URI;
    private static final QName XSD_SCHEMA_QNAME = new QName(XSD_NS, "schema");
    private static final QName XSD_ELEMENT_QNAME = new QName(XSD_NS, "element");
    private static final QName NAME_QNAME = new QName("name");

    // Limiting the number of created QName objects, of which many are equal
    private static final QNameFactory.QNameFactoryUsingReadOnlyCache qnameFactory =
            QNameFactory.QNameFactoryUsingReadOnlyCache.from(collectCommonQNames());

    private final Logger logger = Logger.getLogger(FindingXbrlConceptsTests.class.getName());

    @Test
    @EnabledIf("taxonomyExists")
    void testFindingXbrlConcepts() throws URISyntaxException {
        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        logger.info("Heap memory usage: " + memoryMXBean.getHeapMemoryUsage());

        logger.info("Starting to read taxonomy ...");

        Path rootPath = Paths.get(
                Objects.requireNonNull(
                        FindingXbrlConceptsTests.class.getResource("/taxonomy/NT21_20261217 (SBR Light)/nt21_20261217/META-INF/catalog.xml")
                ).toURI()
        ).getParent().getParent().resolve("taxonomie", "www.nltaxonomie.nl", "nt21").toAbsolutePath();

        Map<URI, Document> taxonomy = readTaxonomy(
                rootPath,
                path -> Files.isRegularFile(path) && Stream.of(".xsd", ".xml").anyMatch(s -> path.getFileName().toString().endsWith(s)),
                DocumentParsers.builder().removingInterElementWhitespace().qNameFactory(qnameFactory).build(),
                URI.create("https://www.nltaxonomie.nl/nt21/")
        );

        logger.info(String.format("Parsed %d documents", taxonomy.size()));
        logger.info("Heap memory usage: " + memoryMXBean.getHeapMemoryUsage());

        List<SchemaConcepts> schemaConceptList = taxonomy.entrySet()
                .stream() // here parallel processing does not buy us much
                .filter(kv -> kv.getValue().documentElement().elementName().equals(XSD_SCHEMA_QNAME))
                .map(kv -> new SchemaConcepts(kv.getKey(), findAllConcreteConcepts(kv.getValue())))
                .sorted(Comparator.comparing(SchemaConcepts::schemaDocUri))
                .toList();

        int conceptCount = schemaConceptList.stream()
                .mapToInt(schemaConcepts -> schemaConcepts.concreteConcepts.size())
                .sum();

        logger.info(String.format("Found %d concepts in %d schema documents", conceptCount, schemaConceptList.size()));
        logger.info("Heap memory usage: " + memoryMXBean.getHeapMemoryUsage());

        GreenNodes.Element schemaConceptsReport = elem("schemaConceptsReport")
                .plusChildren(
                        schemaConceptList.stream()
                                .map(SchemaConcepts::toXml)
                                .map(NodeBuilder::of)
                                .map(NodeBuilder::asCanBeChildBuilder)
                                .toList()
                )
                .build();

        logger.info("Created output XML report (as immutable DOM tree)");
        logger.info("Heap memory usage: " + memoryMXBean.getHeapMemoryUsage());

        Document reportDoc = new Document(GreenNodes.Document.of(schemaConceptsReport));
        // Inefficient to first create an XML string of the output element, on purpose
        String reportDocXml = DocumentPrinters.instance().print(reportDoc);

        logger.info("Created output XML report as XML string");
        logger.info("Heap memory usage: " + memoryMXBean.getHeapMemoryUsage());

        logger.info("Number of cached namespaces: " + qnameFactory.cache().size());

        IO.print(reportDocXml);
    }

    private Map<URI, Document> readTaxonomy(Path rootPath, Predicate<Path> pathFilter, DocumentParser docParser, URI startUri) {
        try (Stream<Path> paths = Files.walk(rootPath)) {
            // Parallel processing, which in this case does speed up processing
            return paths.parallel().filter(pathFilter)
                    .map(path -> docParser.parse(path.toUri()).withUri(convertToOriginalUri(path, rootPath, startUri)))
                    .collect(toUnmodifiableMap(doc -> doc.uriOption().orElseThrow(), doc -> doc));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private List<QName> findAllConcreteConcepts(Document schemaDoc) {
        if (!schemaDoc.documentElement().elementName().equals(XSD_SCHEMA_QNAME)) {
            throw new IllegalArgumentException("Not a schema: " + schemaDoc.uriOption().orElseThrow());
        }

        String tns = schemaDoc.documentElement().attributeOption(new QName("targetNamespace")).orElseThrow();

        return schemaDoc.documentElement()
                .childElementStream(hasName(XSD_ELEMENT_QNAME))
                .filter(hasAttributeValue("abstract", "false"))
                .filter(hasAttributeWithName("name"))
                .map(e -> new QName(tns, e.attribute(NAME_QNAME)))
                .sorted(Comparator.comparing(QName::getNamespaceURI).thenComparing(QName::getLocalPart))
                .toList();
    }

    private URI convertToOriginalUri(Path path, Path rootPath, URI startUri) {
        Path relativePath = rootPath.relativize(path);
        return startUri.resolve(URI.create(relativePath.toString()));
    }

    private boolean taxonomyExists() {
        try {
            return FindingXbrlConceptsTests.class.getResource("/taxonomy/NT21_20261217 (SBR Light)") != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static List<QName> collectCommonQNames() {
        try {
            URI docUri = Objects.requireNonNull(FindingXbrlConceptsTests.class.getResource("/taxonomy/qnameFrequencies.xml")).toURI();
            Document doc = DocumentParsers.instance().parse(docUri);
            return doc.documentElement()
                    .childElementStream(hasLocalName("qname"))
                    .map(e -> new QName(
                            e.attribute(new QName("namespaceUri")),
                            e.attribute(new QName("localPart")),
                            e.attribute(new QName("prefix"))
                    ))
                    .toList();
        } catch (URISyntaxException e) {
            throw new RuntimeException(e);
        }
    }
}
