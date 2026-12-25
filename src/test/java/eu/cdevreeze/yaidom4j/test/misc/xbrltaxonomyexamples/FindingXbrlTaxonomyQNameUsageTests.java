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
import eu.cdevreeze.yaidom4j.dom.Element;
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
import static java.util.stream.Collectors.toUnmodifiableMap;

/**
 * Tests for finding QName usage in a large XBRL taxonomy.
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
class FindingXbrlTaxonomyQNameUsageTests {

    // Limiting the number of created QName objects, of which many are equal
    private static final QNameFactory.NaiveQNameFactory qnameFactory = QNameFactory.NaiveQNameFactory.create();

    private final Logger logger = Logger.getLogger(FindingXbrlTaxonomyQNameUsageTests.class.getName());

    @Test
    @EnabledIf("taxonomyExists")
    void testFindingQNameFrequencies() throws URISyntaxException {
        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        logger.info("Heap memory usage: " + memoryMXBean.getHeapMemoryUsage());

        logger.info("Starting to read taxonomy ...");

        Path rootPath = Paths.get(
                Objects.requireNonNull(
                        FindingXbrlTaxonomyQNameUsageTests.class.getResource("/taxonomy/NT21_20261217 (SBR Light)/nt21_20261217/META-INF/catalog.xml")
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

        Map<QName, Integer> qnameFrequencies = findQNameFrequencies(taxonomy);

        logger.info(String.format("Found %d different QNames in %d taxonomy documents", qnameFrequencies.size(), taxonomy.size()));
        logger.info("Heap memory usage: " + memoryMXBean.getHeapMemoryUsage());

        GreenNodes.Element qnameUsageReport = elem("qnameFrequenciesReport")
                .plusChildren(
                        qnameFrequencies.entrySet().stream()
                                .sorted(Map.Entry.comparingByValue())
                                .map(kv -> elem("qname")
                                        .plusAttribute("name", kv.getKey().toString())
                                        .plusAttribute("namespaceUri", kv.getKey().getNamespaceURI())
                                        .plusAttribute("localPart", kv.getKey().getLocalPart())
                                        .plusAttribute("prefix", kv.getKey().getPrefix())
                                        .plusAttribute("frequency", String.valueOf(kv.getValue())))
                                .map(NodeBuilder::asCanBeChildBuilder)
                                .toList()
                                .reversed()
                )
                .build();

        logger.info("Created output XML report (as immutable DOM tree)");
        logger.info("Heap memory usage: " + memoryMXBean.getHeapMemoryUsage());

        Document reportDoc = new Document(GreenNodes.Document.of(qnameUsageReport));
        // Inefficient to first create an XML string of the output element, on purpose
        String reportDocXml = DocumentPrinters.instance().print(reportDoc);

        logger.info("Created output XML report as XML string");
        logger.info("Heap memory usage: " + memoryMXBean.getHeapMemoryUsage());

        IO.print(reportDocXml);
    }

    private Map<QName, Integer> findQNameFrequencies(Map<URI, Document> taxonomy) {
        Map<QName, Integer> qnameFrequencies = new HashMap<>();
        taxonomy.values().forEach(document -> findQNameFrequencies(document)
                .forEach((key, _) -> qnameFrequencies.put(key, qnameFrequencies.getOrDefault(key, 0) + 1)));
        return Map.copyOf(qnameFrequencies);
    }

    private Map<QName, Integer> findQNameFrequencies(Document document) {
        Map<QName, Integer> qnameFrequencies = new HashMap<>();
        document.documentElement()
                .descendantOrSelfElementStream()
                .forEach(e -> findQNameFrequenciesInSingleElement(e)
                        .forEach((key, _) -> qnameFrequencies.put(key, qnameFrequencies.getOrDefault(key, 0) + 1)));
        return Map.copyOf(qnameFrequencies);
    }

    private Map<QName, Integer> findQNameFrequenciesInSingleElement(Element element) {
        Map<QName, Integer> qnameFrequencies = new HashMap<>();
        qnameFrequencies.put(element.elementName(), 1);
        element.attributes()
                .forEach((key, _) -> qnameFrequencies.put(key, qnameFrequencies.getOrDefault(key, 0) + 1));
        return Map.copyOf(qnameFrequencies);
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

    private URI convertToOriginalUri(Path path, Path rootPath, URI startUri) {
        Path relativePath = rootPath.relativize(path);
        return startUri.resolve(URI.create(relativePath.toString()));
    }

    private boolean taxonomyExists() {
        try {
            return FindingXbrlTaxonomyQNameUsageTests.class.getResource("/taxonomy/NT21_20261217 (SBR Light)") != null;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
