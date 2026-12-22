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

package eu.cdevreeze.yaidom4j.test.domtest;

import eu.cdevreeze.yaidom4j.core.NamespaceScope;
import eu.cdevreeze.yaidom4j.dom.GreenNodes.Document;
import eu.cdevreeze.yaidom4j.dom.GreenNodes.Element;
import org.junit.jupiter.api.Test;

import javax.xml.namespace.QName;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static eu.cdevreeze.yaidom4j.dom.NodeBuilder.doc;
import static eu.cdevreeze.yaidom4j.dom.NodeBuilder.elem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Example test showing equality of different XML documents that use different namespace prefixes and namespace
 * declarations in different elements but that are otherwise equal.
 * <p>
 * The test example is taken from <a href="https://www.lenzconsulting.com/namespaces/">Understanding XML Namespaces</a>
 * (and slightly adapted).
 *
 * @author Chris de Vreeze
 */
class GreenTreeXmlEqualityTests {

    @Test
    void testXmlEquality() {
        Document doc1 = Objects.requireNonNull(getDocument1());
        Document doc2 = Objects.requireNonNull(getDocument2());

        assertEquals(doc1.documentElement().toGreenClarkNode(), doc2.documentElement().toGreenClarkNode());

        List<Element> allElems1 = doc1.documentElement().descendantOrSelfElementStream().toList();
        List<Element> allElems2 = doc2.documentElement().descendantOrSelfElementStream().toList();

        boolean areEqual = allElems1.size() == allElems2.size() &&
                IntStream.range(0, allElems1.size())
                        .allMatch(i -> allElems1.get(i).toGreenClarkNode().equals(allElems2.get(i).toGreenClarkNode()));

        assertTrue(areEqual);

        Set<QName> elementNames1 = doc1.documentElement().descendantOrSelfElementStream()
                .map(Element::name)
                .collect(Collectors.toSet());
        Set<QName> elementNames2 = doc2.documentElement().descendantOrSelfElementStream()
                .map(Element::name)
                .collect(Collectors.toSet());

        assertEquals(elementNames1, elementNames2);

        assertEquals(
                Set.of(
                        new QName("http://www.w3.org/2005/Atom", "rights"),
                        new QName("http://www.w3.org/1999/xhtml", "div"),
                        new QName("http://www.w3.org/2005/Atom", "feed"),
                        new QName("http://www.w3.org/2005/Atom", "title")
                ),
                elementNames1
        );
    }

    private static String divText() {
        return """
                You may not read, utter, interpret, or otherwise
                verbally process the words
                contained in this feed without express written
                permission from the authors.""";
    }

    private static Document getDocument1() {
        String atomNs = "http://www.w3.org/2005/Atom";
        String xhtmlNs = "http://www.w3.org/1999/xhtml";
        String myNs = "http://xmlportfolio.com/xmlguild-examples";

        NamespaceScope nsScope = new NamespaceScope(Map.of("", atomNs, "xhtml", xhtmlNs, "my", myNs));

        return doc(
                elem(new QName(atomNs, "feed", ""))
                        .plusChild(elem(new QName(atomNs, "title", "")).withText("Example Feed"))
                        .plusChild(
                                elem(new QName(atomNs, "rights", ""))
                                        .plusAttribute(new QName("type"), "xhtml")
                                        .plusAttribute(new QName(myNs, "type", "my"), "silly")
                                        .plusChild(elem(new QName(xhtmlNs, "div", "xhtml")).withText(divText()))
                        )
        ).build(nsScope);
    }

    private static Document getDocument2() {
        String atomNs = "http://www.w3.org/2005/Atom";
        String xhtmlNs = "http://www.w3.org/1999/xhtml";
        String exampleNs = "http://xmlportfolio.com/xmlguild-examples";

        return doc(
                elem(new QName(atomNs, "feed", ""))
                        .plusChild(elem(new QName(atomNs, "title", "")).withText("Example Feed"))
                        .plusChild(
                                elem(new QName(atomNs, "rights", ""))
                                        .plusAttribute(new QName("type"), "xhtml")
                                        .plusAttribute(new QName(exampleNs, "type", "example"), "silly")
                                        .plusChild(elem(new QName(xhtmlNs, "div", "")).withText(divText()))
                        )
        ).build();
    }
}
