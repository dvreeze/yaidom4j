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

package eu.cdevreeze.yaidom4j.test.parsetest;

import module java.base;
import module java.xml;
import eu.cdevreeze.yaidom4j.dom.Document;
import eu.cdevreeze.yaidom4j.dom.GreenClarkNodes;
import eu.cdevreeze.yaidom4j.io.*;
import eu.cdevreeze.yaidom4j.jaxp.DocumentBuilders;
import eu.cdevreeze.yaidom4j.jaxp.SaxParsers;
import eu.cdevreeze.yaidom4j.jaxp.TransformerHandlers;
import eu.cdevreeze.yaidom4j.test.testsupport.saxon.SaxonNodes;
import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.XdmNode;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Document parsing test.
 * <p>
 * This is not a regular unit test, in that it assumes node querying etc. to work correctly.
 *
 * @author Chris de Vreeze
 */
class ParsingTests {

    private static final String relativeXmlPath = "/sample-xbrl-instance.xml";

    private static final Processor saxonProcessor = new Processor();

    private static @Nullable Document document;

    @BeforeAll
    public static void parseDocument() throws SaxonApiException, IOException {
        URL url = Objects.requireNonNull(ParsingTests.class.getResource(relativeXmlPath));

        XdmNode docNode = saxonProcessor.newDocumentBuilder().build(
                new StreamSource(url.openStream())
        );
        document = new Document(new SaxonNodes.Document(docNode).toGreenTreeNode())
                .removeInterElementWhitespace();
    }

    @Test
    void testSimpleParsing() throws IOException {
        URL url = Objects.requireNonNull(ParsingTests.class.getResource(relativeXmlPath));

        DocumentParser docParser = DocumentParsers.builder().removingInterElementWhitespace().build();
        Document doc = docParser.parse(new InputSource(url.openStream()));

        assertEquals(
                combineAdjacentTextNodes(Objects.requireNonNull(document).documentElement().greenTreeNode().toGreenClarkNode()).removeInterElementWhitespace(),
                combineAdjacentTextNodes(doc.documentElement().greenTreeNode().toGreenClarkNode().removeInterElementWhitespace())
        );
    }

    @Test
    void testSaxBasedParsing() throws URISyntaxException {
        URL url = Objects.requireNonNull(ParsingTests.class.getResource(relativeXmlPath));

        DocumentProducingSaxHandler handler = new DocumentProducingSaxHandler();
        SaxParsers.parse(url.toURI(), handler);
        Document doc = handler.resultingDocument();

        assertEquals(
                combineAdjacentTextNodes(Objects.requireNonNull(document).documentElement().greenTreeNode().toGreenClarkNode()).removeInterElementWhitespace(),
                combineAdjacentTextNodes(doc.documentElement().greenTreeNode().toGreenClarkNode().removeInterElementWhitespace())
        );
    }

    @Test
    void testDomBasedParsing() throws URISyntaxException {
        URL url = Objects.requireNonNull(ParsingTests.class.getResource(relativeXmlPath));

        org.w3c.dom.Document w3cDoc = DocumentBuilders.parse(url.toURI());
        Document doc = new Document(JaxpDomToImmutableDomConverter.convertDocument(w3cDoc));

        assertEquals(
                combineAdjacentTextNodes(Objects.requireNonNull(document).documentElement().greenTreeNode().toGreenClarkNode()).removeInterElementWhitespace(),
                combineAdjacentTextNodes(doc.documentElement().greenTreeNode().toGreenClarkNode().removeInterElementWhitespace())
        );
    }

    @Test
    void testTransformerBasedParsing() throws ParserConfigurationException, SAXException, IOException {
        URL url = Objects.requireNonNull(ParsingTests.class.getResource(relativeXmlPath));

        TransformerHandler th = TransformerHandlers.newTransformerHandler();
        ImmutableDomResult domResult = new ImmutableDomResult();
        th.setResult(domResult);
        XMLReader saxReader = SaxParsers.newNonValidatingSaxParserFactory().newSAXParser().getXMLReader();
        saxReader.setContentHandler(th);
        saxReader.parse(new InputSource(url.openStream()));
        Document doc = domResult.getDocument();

        assertEquals(
                removeComments(
                        combineAdjacentTextNodes(Objects.requireNonNull(document).documentElement().greenTreeNode().toGreenClarkNode()).removeInterElementWhitespace()
                ),
                removeComments(
                        combineAdjacentTextNodes(doc.documentElement().greenTreeNode().toGreenClarkNode().removeInterElementWhitespace())
                )
        );
    }

    // Comparing with Saxon

    private static GreenClarkNodes.Element removeComments(GreenClarkNodes.Element element) {
        return element.transformDescendantOrSelfElements(e ->
                e.withChildren(e.children().stream().filter(n -> !(n instanceof GreenClarkNodes.Comment)).toList())
        );
    }

    private static GreenClarkNodes.Element combineAdjacentTextNodes(GreenClarkNodes.Element element) {
        return element.transformDescendantOrSelfElements(elem ->
                elem.withChildren(List.copyOf(combineAdjacentTextNodes(elem.children())))
        );
    }

    private static List<GreenClarkNodes.CanBeChild> combineAdjacentTextNodes(List<GreenClarkNodes.CanBeChild> nodes) {
        if (nodes.isEmpty()) {
            return nodes;
        }
        if (!(nodes.getFirst() instanceof GreenClarkNodes.Text)) {
            GreenClarkNodes.CanBeChild firstNode = nodes.getFirst();
            List<GreenClarkNodes.CanBeChild> remainder = nodes.subList(1, nodes.size());

            // Recursion
            List<GreenClarkNodes.CanBeChild> remainderWithCombinedTextNodes = combineAdjacentTextNodes(remainder);

            List<GreenClarkNodes.CanBeChild> result = new ArrayList<>();
            result.add(firstNode);
            result.addAll(remainderWithCombinedTextNodes);
            return List.copyOf(result);
        }

        List<GreenClarkNodes.CanBeChild> adjacentTextNodes = nodes.stream().takeWhile(n -> (n instanceof GreenClarkNodes.Text)).toList();
        List<GreenClarkNodes.CanBeChild> remainder = nodes.stream().dropWhile(n -> (n instanceof GreenClarkNodes.Text)).toList();
        List<GreenClarkNodes.CanBeChild> combinedTextNodes = adjacentTextNodes.isEmpty() ?
                List.of() :
                List.of(new GreenClarkNodes.Text(
                        adjacentTextNodes.stream()
                                .map(n -> ((GreenClarkNodes.Text) n).value())
                                .collect(Collectors.joining())
                ));

        // Recursion
        List<GreenClarkNodes.CanBeChild> remainderWithCombinedTextNodes = combineAdjacentTextNodes(remainder);

        List<GreenClarkNodes.CanBeChild> result = new ArrayList<>(combinedTextNodes);
        result.addAll(remainderWithCombinedTextNodes);
        return List.copyOf(result);
    }
}
