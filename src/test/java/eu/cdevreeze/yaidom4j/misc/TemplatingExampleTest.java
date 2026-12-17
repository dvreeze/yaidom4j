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

package eu.cdevreeze.yaidom4j.misc;

import eu.cdevreeze.yaidom4j.dom.Document;
import eu.cdevreeze.yaidom4j.dom.Element;
import eu.cdevreeze.yaidom4j.dom.GreenNodeBuilders;
import eu.cdevreeze.yaidom4j.dom.GreenNodes;
import eu.cdevreeze.yaidom4j.internal.PreconditionUtil;
import eu.cdevreeze.yaidom4j.io.DocumentParser;
import eu.cdevreeze.yaidom4j.io.DocumentParsers;
import eu.cdevreeze.yaidom4j.io.DocumentPrinter;
import eu.cdevreeze.yaidom4j.io.DocumentPrinters;
import org.junit.jupiter.api.Test;

import javax.xml.namespace.QName;
import java.net.URISyntaxException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static eu.cdevreeze.yaidom4j.dom.Element.hasName;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Poor man's templating test. Borrowed from <a href="http://www.w3schools.com/Xml/xsl_templates.asp">templates</a>,
 * but using yaidom4j instead of XSLT.
 * <p>
 * This is not a unit test.
 *
 * @author Chris de Vreeze
 */
class TemplatingExampleTest {

    // TODO Make this code far more ergonomic. This implies tweaking the yaidom4j public API itself!

    @Test
    void testTemplatingExample() throws URISyntaxException {
        DocumentParser docParser = DocumentParsers.builder().removingInterElementWhitespace().build();
        Document doc = docParser
                .parse(
                        Objects.requireNonNull(TemplatingExampleTest.class
                                .getResource("/transformationexamples/catalog.xml")).toURI()
                );

        GreenNodeBuilders.ElementBuilder docElem = GreenNodeBuilders.ElementBuilder.of(doc.documentElement().greenTreeNode());
        GreenNodes.Element htmlElement = transform(docElem).build();

        if (Boolean.parseBoolean(System.getProperty("debugTemplatingExampleTest"))) {
            DocumentPrinter docPrinter = DocumentPrinters.instance();
            System.out.println();
            System.out.println(docPrinter.print(Element.of(htmlElement)));
        }

        GreenNodes.Element tableExtractedFromCatalog =
                docElem.withName(new QName("table"))
                        .transformChildElements(cdElem ->
                                GreenNodeBuilders.elem("tr")
                                        .plusChildren(
                                                cdElem.childElementStream(GreenNodeBuilders.ElementBuilder.hasName("title"))
                                                        .findFirst().map(e -> e.withName(new QName("td")).asCanBeChildBuilder()).stream().toList()
                                        )
                                        .plusChildren(
                                                cdElem.childElementStream(GreenNodeBuilders.ElementBuilder.hasName("artist"))
                                                        .findFirst().map(e -> e.withName(new QName("td")).asCanBeChildBuilder()).stream().toList()
                                        )
                        ).build();

        GreenNodes.Element tableExtractedFromHtml =
                transformChildElementsToNodeLists(
                        GreenNodeBuilders.ElementBuilder.of(htmlElement)
                                .descendantElementStream(GreenNodeBuilders.ElementBuilder.hasName("table"))
                                .findFirst()
                                .orElseThrow()
                                .withAttributes(Map.of()),
                        che ->
                                che.childElementStream(GreenNodeBuilders.ElementBuilder.hasName("th")).findAny().isEmpty() ?
                                        List.of(che) :
                                        List.of()
                ).build();

        assertEquals(tableExtractedFromCatalog.toGreenClarkNode(), tableExtractedFromHtml.toGreenClarkNode());
    }

    @Test
    void testTemplatingExampleWithSorting() throws URISyntaxException {
        DocumentParser docParser = DocumentParsers.builder().removingInterElementWhitespace().build();
        Document doc = docParser
                .parse(
                        Objects.requireNonNull(TemplatingExampleTest.class
                                .getResource("/transformationexamples/catalog.xml")).toURI()
                );

        GreenNodeBuilders.ElementBuilder docElem = GreenNodeBuilders.ElementBuilder.of(doc.documentElement().greenTreeNode());
        GreenNodes.Element htmlElement = transformSortingOnArtist(docElem).build();

        if (Boolean.parseBoolean(System.getProperty("debugTemplatingExampleTest"))) {
            DocumentPrinter docPrinter = DocumentPrinters.instance();
            System.out.println();
            System.out.println(docPrinter.print(Element.of(htmlElement)));
        }

        GreenNodes.Element tableExtractedFromCatalog =
                docElem.withName(new QName("table"))
                        .transformChildElements(cdElem ->
                                GreenNodeBuilders.elem("tr")
                                        .plusChildren(
                                                cdElem.childElementStream(GreenNodeBuilders.ElementBuilder.hasName("title"))
                                                        .findFirst().map(e -> e.withName(new QName("td")).asCanBeChildBuilder()).stream().toList()
                                        )
                                        .plusChildren(
                                                cdElem.childElementStream(GreenNodeBuilders.ElementBuilder.hasName("artist"))
                                                        .findFirst().map(e -> e.withName(new QName("td")).asCanBeChildBuilder()).stream().toList()
                                        )
                        ).build();

        GreenNodes.Element tableExtractedFromHtml =
                transformChildElementsToNodeLists(
                        GreenNodeBuilders.ElementBuilder.of(htmlElement)
                                .descendantElementStream(GreenNodeBuilders.ElementBuilder.hasName("table"))
                                .findFirst()
                                .orElseThrow()
                                .withAttributes(Map.of()),
                        che ->
                                che.childElementStream(GreenNodeBuilders.ElementBuilder.hasName("th")).findAny().isEmpty() ?
                                        List.of(che) :
                                        List.of()
                ).build();

        assertEquals(
                tableExtractedFromCatalog.toGreenClarkNode().childElementStream().collect(Collectors.toSet()),
                tableExtractedFromHtml.toGreenClarkNode().childElementStream().collect(Collectors.toSet())
        );
    }

    @Test
    void testTemplatingExampleMappingToParagraphs() throws URISyntaxException {
        DocumentParser docParser = DocumentParsers.builder().removingInterElementWhitespace().build();
        Document doc = docParser
                .parse(
                        Objects.requireNonNull(TemplatingExampleTest.class
                                .getResource("/transformationexamples/catalog.xml")).toURI()
                );

        GreenNodeBuilders.ElementBuilder docElem = GreenNodeBuilders.ElementBuilder.of(doc.documentElement().greenTreeNode());
        GreenNodes.Element htmlElement = transformToParagraphs(docElem).build();

        if (Boolean.parseBoolean(System.getProperty("debugTemplatingExampleTest"))) {
            DocumentPrinter docPrinter = DocumentPrinters.instance();
            System.out.println();
            System.out.println(docPrinter.print(Element.of(htmlElement)));
        }

        Set<String> titlesFromCatalog =
                doc.documentElement().descendantElementStream(hasName("title"))
                        .map(Element::text)
                        .collect(Collectors.toSet());

        Set<String> titlesFromHtml =
                htmlElement.descendantElementStream()
                        .filter(e -> e.text().contains("Title:"))
                        .map(e -> e.childElementStream(GreenNodes.Element.hasName("span")).findFirst()
                                .orElseThrow().text())
                        .collect(Collectors.toSet());

        assertEquals(titlesFromCatalog, titlesFromHtml);
    }

    GreenNodeBuilders.ElementBuilder transform(GreenNodeBuilders.ElementBuilder catalogElement) {
        PreconditionUtil.checkArgument(catalogElement.name().equals(new QName("catalog")));

        return GreenNodeBuilders.elem("html")
                .plusChild(GreenNodeBuilders.elem("body")
                        .plusChild(GreenNodeBuilders.elem("h2").withText("My CD Collection"))
                        .plusChild(
                                GreenNodeBuilders.elem("table")
                                        .plusAttribute(new QName("border"), "1")
                                        .plusChild(
                                                GreenNodeBuilders.elem("tr")
                                                        .plusAttribute(new QName("bgcolor"), "#9acd32")
                                                        .plusChild(GreenNodeBuilders.elem("th").withText("Title"))
                                                        .plusChild(GreenNodeBuilders.elem("th").withText("Artist"))
                                        )
                                        .plusChildren(
                                                catalogElement.childElementStream(GreenNodeBuilders.ElementBuilder.hasName("cd"))
                                                        .map(this::transformCdElement)
                                                        .collect(Collectors.toUnmodifiableList())
                                        )
                        )
                );
    }

    GreenNodeBuilders.ElementBuilder transformSortingOnArtist(GreenNodeBuilders.ElementBuilder catalogElement) {
        PreconditionUtil.checkArgument(catalogElement.name().equals(new QName("catalog")));

        return GreenNodeBuilders.elem("html")
                .plusChild(GreenNodeBuilders.elem("body")
                        .plusChild(GreenNodeBuilders.elem("h2").withText("My CD Collection"))
                        .plusChild(
                                GreenNodeBuilders.elem("table")
                                        .plusAttribute(new QName("border"), "1")
                                        .plusChild(
                                                GreenNodeBuilders.elem("tr")
                                                        .plusAttribute(new QName("bgcolor"), "#9acd32")
                                                        .plusChild(GreenNodeBuilders.elem("th").withText("Title"))
                                                        .plusChild(GreenNodeBuilders.elem("th").withText("Artist"))
                                        )
                                        .plusChildren(
                                                catalogElement.childElementStream(GreenNodeBuilders.ElementBuilder.hasName("cd"))
                                                        .sorted(Comparator.comparing(
                                                                cdElem -> cdElem.childElementStream(GreenNodeBuilders.ElementBuilder.hasName("artist"))
                                                                        .findAny().orElseThrow().text()
                                                        ))
                                                        .map(this::transformCdElement)
                                                        .collect(Collectors.toUnmodifiableList())
                                        )
                        )
                );
    }

    GreenNodeBuilders.ElementBuilder transformToParagraphs(GreenNodeBuilders.ElementBuilder catalogElement) {
        PreconditionUtil.checkArgument(catalogElement.name().equals(new QName("catalog")));

        return GreenNodeBuilders.elem("html")
                .plusChild(
                        GreenNodeBuilders.elem("body")
                                .plusChild(GreenNodeBuilders.elem("h2").withText("My CD Collection"))
                                .plusChildren(
                                        catalogElement.childElementStream(GreenNodeBuilders.ElementBuilder.hasName("cd"))
                                                .map(this::mapCdElemToParagraph)
                                                .collect(Collectors.toUnmodifiableList())
                                )
                );
    }

    private GreenNodeBuilders.ElementBuilder transformCdElement(GreenNodeBuilders.ElementBuilder cdElement) {
        PreconditionUtil.checkArgument(cdElement.name().equals(new QName("cd")));

        String title = cdElement.childElementStream(GreenNodeBuilders.ElementBuilder.hasName("title"))
                .findFirst().orElseThrow().text();
        String artist = cdElement.childElementStream(GreenNodeBuilders.ElementBuilder.hasName("artist"))
                .findFirst().orElseThrow().text();
        return GreenNodeBuilders.elem("tr")
                .plusChild(
                        GreenNodeBuilders.elem("td").withText(title)
                )
                .plusChild(
                        GreenNodeBuilders.elem("td").withText(artist)
                );
    }

    private GreenNodeBuilders.ElementBuilder mapCdElemToParagraph(GreenNodeBuilders.ElementBuilder cdElement) {
        PreconditionUtil.checkArgument(cdElement.name().equals(new QName("cd")));

        return GreenNodeBuilders.elem("p")
                .plusChildren(
                        transformChildElementsToNodeLists(cdElement, e -> {
                            if (GreenNodeBuilders.ElementBuilder.hasName("title").test(e)) {
                                return mapTitleElemToNodes(e);
                            } else if (GreenNodeBuilders.ElementBuilder.hasName("artist").test(e)) {
                                return mapArtistElemToNodes(e);
                            } else {
                                return List.of();
                            }
                        }).children()
                );
    }

    private List<GreenNodeBuilders.NodeBuilder> mapTitleElemToNodes(GreenNodeBuilders.ElementBuilder titleElement) {
        PreconditionUtil.checkArgument(titleElement.name().equals(new QName("title")));

        return List.of(
                GreenNodeBuilders.text("Title: "),
                GreenNodeBuilders.elem("span")
                        .withText(titleElement.text())
                        .plusAttribute(new QName("style"), "color:#ff0000"),
                GreenNodeBuilders.elem("br")
        );
    }

    private List<GreenNodeBuilders.NodeBuilder> mapArtistElemToNodes(GreenNodeBuilders.ElementBuilder artistElement) {
        PreconditionUtil.checkArgument(artistElement.name().equals(new QName("artist")));

        return List.of(
                GreenNodeBuilders.text("Artist: "),
                GreenNodeBuilders.elem("span")
                        .withText(artistElement.text())
                        .plusAttribute(new QName("style"), "color:#00ff00"),
                GreenNodeBuilders.elem("br")
        );
    }

    private GreenNodeBuilders.ElementBuilder transformChildElementsToNodeLists(
            GreenNodeBuilders.ElementBuilder element,
            Function<GreenNodeBuilders.ElementBuilder, List<GreenNodeBuilders.NodeBuilder>> f
    ) {
        return element.withChildren(
                element.children()
                        .stream()
                        .flatMap(ch -> switch (ch) {
                            case GreenNodeBuilders.ElementBuilder che ->
                                    f.apply(che).stream().map(GreenNodeBuilders.NodeBuilder::asCanBeChildBuilder);
                            default -> Stream.of(ch);
                        })
                        .toList()
        );
    }
}
