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

package eu.cdevreeze.yaidom4j.test.testsupport;

import eu.cdevreeze.yaidom4j.core.QNameFactory;
import org.jspecify.annotations.NullMarked;

import javax.xml.XMLConstants;
import javax.xml.namespace.QName;
import java.util.Map;
import java.util.Optional;

/**
 * {@link QNameFactory} for use in the domain of XBRL. The idea is to prevent the repeated creation
 * of equal but different {@link QName} instances.
 *
 * @author Chris de Vreeze
 */
@NullMarked
public class QNameFactoryForXbrl implements QNameFactory {

    private static final String XS_NS = "http://www.w3.org/2001/XMLSchema";
    private static final String LINK_NS = "http://www.xbrl.org/2003/linkbase";
    private static final String XLINK_NS = "http://www.w3.org/1999/xlink";
    private static final String XBRLI_NS = "http://www.xbrl.org/2003/instance";
    private static final String GEN_NS = "http://xbrl.org/2008/generic";

    private static final Map<String, Map<String, QName>> KNOWN_QNAMES = getKnownQNames();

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

    private static Map<String, Map<String, QName>> getKnownQNames() {
        // TODO Make far more complete
        return Map.ofEntries(
                Map.entry(
                        XMLConstants.NULL_NS_URI, Map.ofEntries(
                                Map.entry("id", new QName("id")),
                                Map.entry("name", new QName("name")),
                                Map.entry("abstract", new QName("abstract")),
                                Map.entry("namespace", new QName("namespace")),
                                Map.entry("schemaLocation", new QName("schemaLocation")),
                                Map.entry("nillable", new QName("nillable")),
                                Map.entry("substitutionGroup", new QName("substitutionGroup")),
                                Map.entry("type", new QName("type")),
                                Map.entry("targetNamespace", new QName("targetNamespace"))
                        )
                ),
                Map.entry(
                        XS_NS, Map.ofEntries(
                                Map.entry("schema", new QName(XS_NS, "schema", "xs")),
                                Map.entry("element", new QName(XS_NS, "element", "xs")),
                                Map.entry("import", new QName(XS_NS, "import", "xs")),
                                Map.entry("annotation", new QName(XS_NS, "annotation", "xs")),
                                Map.entry("appinfo", new QName(XS_NS, "appinfo", "xs"))
                        )
                ),
                Map.entry(
                        LINK_NS, Map.ofEntries(
                                Map.entry("linkbaseRef", new QName(LINK_NS, "linkbaseRef", "link")),
                                Map.entry("linkbase", new QName(LINK_NS, "linkbase", "link")),
                                Map.entry("roleRef", new QName(LINK_NS, "roleRef", "link")),
                                Map.entry("arcroleRef", new QName(LINK_NS, "arcroleRef", "link")),
                                Map.entry("labelLink", new QName(LINK_NS, "labelLink", "link")),
                                Map.entry("label", new QName(LINK_NS, "label", "link")),
                                Map.entry("labelArc", new QName(LINK_NS, "labelArc", "link")),
                                Map.entry("loc", new QName(LINK_NS, "loc", "link")),
                                Map.entry("referenceLink", new QName(LINK_NS, "referenceLink", "link")),
                                Map.entry("reference", new QName(LINK_NS, "reference", "link")),
                                Map.entry("referenceArc", new QName(LINK_NS, "referenceArc", "link")),
                                Map.entry("presentationLink", new QName(LINK_NS, "presentationLink", "link")),
                                Map.entry("presentationArc", new QName(LINK_NS, "presentationArc", "link")),
                                Map.entry("definitionLink", new QName(LINK_NS, "definitionLink", "link")),
                                Map.entry("definitionArc", new QName(LINK_NS, "definitionArc", "link"))
                        )
                ),
                Map.entry(
                        XLINK_NS, Map.ofEntries(
                                Map.entry("arcrole", new QName(XLINK_NS, "arcrole", "xlink")),
                                Map.entry("href", new QName(XLINK_NS, "href", "xlink")),
                                Map.entry("label", new QName(XLINK_NS, "label", "xlink")),
                                Map.entry("role", new QName(XLINK_NS, "role", "xlink")),
                                Map.entry("from", new QName(XLINK_NS, "from", "xlink")),
                                Map.entry("to", new QName(XLINK_NS, "to", "xlink")),
                                Map.entry("type", new QName(XLINK_NS, "type", "xlink")),
                                Map.entry("extended", new QName(XLINK_NS, "extended", "xlink"))
                        )
                ),
                Map.entry(
                        XBRLI_NS, Map.ofEntries(
                                Map.entry("periodType", new QName(XBRLI_NS, "periodType", "xbrli"))
                        )
                ),
                Map.entry(
                        GEN_NS, Map.ofEntries(
                                Map.entry("link", new QName(GEN_NS, "link", "gen")),
                                Map.entry("arc", new QName(GEN_NS, "arc", "gen"))
                        )
                )
        );
    }
}
