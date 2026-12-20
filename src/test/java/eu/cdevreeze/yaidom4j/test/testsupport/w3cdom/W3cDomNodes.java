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

package eu.cdevreeze.yaidom4j.test.testsupport.w3cdom;

import module java.base;
import module java.xml;
import eu.cdevreeze.yaidom4j.core.NamespaceScope;
import eu.cdevreeze.yaidom4j.dom.GreenClarkNodes;
import eu.cdevreeze.yaidom4j.dom.GreenNodes;
import eu.cdevreeze.yaidom4j.internal.PreconditionUtil;
import eu.cdevreeze.yaidom4j.io.JaxpDomToImmutableDomConverter;
import eu.cdevreeze.yaidom4j.queryapi.ElementApi;
import eu.cdevreeze.yaidom4j.queryapi.NodeApi;
import org.jspecify.annotations.NullMarked;

/**
 * W3C DOM node wrappers.
 *
 * @author Chris de Vreeze
 */
@NullMarked
public class W3cDomNodes {

    private W3cDomNodes() {
    }

    public static Optional<Node> optionalNodeFrom(org.w3c.dom.Node w3cDomNode) {
        return switch (w3cDomNode.getNodeType()) {
            case org.w3c.dom.Node.ELEMENT_NODE -> Optional.of(new Element((org.w3c.dom.Element) w3cDomNode));
            case org.w3c.dom.Node.CDATA_SECTION_NODE, org.w3c.dom.Node.TEXT_NODE ->
                    Optional.of(new Text((org.w3c.dom.Text) w3cDomNode));
            case org.w3c.dom.Node.COMMENT_NODE -> Optional.of(new Comment((org.w3c.dom.Comment) w3cDomNode));
            case org.w3c.dom.Node.PROCESSING_INSTRUCTION_NODE ->
                    Optional.of(new ProcessingInstruction((org.w3c.dom.ProcessingInstruction) w3cDomNode));
            case org.w3c.dom.Node.DOCUMENT_NODE -> Optional.of(new Document((org.w3c.dom.Document) w3cDomNode));
            case org.w3c.dom.Node.ATTRIBUTE_NODE -> Optional.of(new Attribute((Attr) w3cDomNode));
            default -> Optional.empty();
        };
    }

    public sealed interface Node extends NodeApi<Node> permits CanBeChild, Document, Attribute {

        org.w3c.dom.Node underlyingNode();

        boolean isElement();

        GreenNodes.Node toGreenTreeNode();

        GreenClarkNodes.Node toClarkNode();

        @Override
        default Optional<Node> parentOption() {
            return Optional.ofNullable(underlyingNode().getParentNode())
                    .flatMap(W3cDomNodes::optionalNodeFrom);
        }

        @Override
        default Stream<Node> ancestorOrSelfStream() {
            // Recursive
            return Stream.concat(Stream.of(this), parentOption().stream().flatMap(Node::ancestorOrSelfStream));
        }

        @Override
        default Stream<Node> ancestorOrSelfStream(Predicate<? super Node> predicate) {
            return ancestorOrSelfStream().filter(predicate);
        }

        @Override
        default Stream<Node> ancestorStream() {
            return ancestorOrSelfStream().skip(1);
        }

        @Override
        default Stream<Node> ancestorStream(Predicate<? super Node> predicate) {
            return ancestorStream().filter(predicate);
        }

        @Override
        default Stream<Node> childStream() {
            NodeList childNodeList = underlyingNode().getChildNodes();
            return IntStream.range(0, childNodeList.getLength())
                    .mapToObj(childNodeList::item)
                    .flatMap(n -> optionalNodeFrom(n).stream());
        }

        @Override
        default Stream<Node> childStream(Predicate<? super Node> predicate) {
            return childStream().filter(predicate);
        }

        @Override
        default Stream<Node> descendantOrSelfStream() {
            // Recursive
            return Stream.concat(
                    Stream.of(this),
                    childStream().flatMap(Node::descendantOrSelfStream)
            );
        }

        @Override
        default Stream<Node> descendantOrSelfStream(Predicate<? super Node> predicate) {
            return descendantOrSelfStream().filter(predicate);
        }

        @Override
        default Stream<Node> descendantStream() {
            return descendantOrSelfStream().skip(1);
        }

        @Override
        default Stream<Node> descendantStream(Predicate<? super Node> predicate) {
            return descendantStream().filter(predicate);
        }

        @Override
        default Stream<Node> topmostDescendantOrSelfStream(Predicate<? super Node> predicate) {
            // Inefficient, and incorrect
            return descendantOrSelfStream(predicate)
                    .filter(n -> n.ancestorStream().noneMatch(predicate));
        }

        @Override
        default Stream<Node> topmostDescendantStream(Predicate<? super Node> predicate) {
            // Inefficient, and incorrect
            return descendantStream(predicate)
                    .filter(n -> n.ancestorStream().noneMatch(predicate));
        }

        @Override
        default Optional<Node> navigate(List<Integer> nodeNavigationPath) {
            if (nodeNavigationPath.isEmpty()) {
                return Optional.of(this);
            } else {
                int step = nodeNavigationPath.getFirst();
                List<Integer> remainingNodePath = nodeNavigationPath.stream().skip(1).toList();

                PreconditionUtil.checkArgument(step >= 0);
                Optional<Node> nextNodeOption = this.childStream().skip(step).findFirst();
                // Recursion
                return nextNodeOption.flatMap(node -> node.navigate(remainingNodePath));
            }
        }
    }

    public static final class Document implements Node {

        private final org.w3c.dom.Document w3cDomNode;

        public Document(org.w3c.dom.Document w3cDomNode) {
            PreconditionUtil.checkArgument(w3cDomNode.getNodeType() == org.w3c.dom.Node.DOCUMENT_NODE);
            this.w3cDomNode = w3cDomNode;
        }

        public Optional<URI> uriOption() {
            return Optional.ofNullable(underlyingNode().getDocumentURI())
                    .map(URI::create);
        }

        public Element documentElement() {
            return childStream().filter(n -> n instanceof Element)
                    .map(n -> (Element) n)
                    .findFirst()
                    .orElseThrow();
        }

        @Override
        public org.w3c.dom.Document underlyingNode() {
            return w3cDomNode;
        }

        @Override
        public boolean isElement() {
            return false;
        }

        @Override
        public GreenNodes.Document toGreenTreeNode() {
            return JaxpDomToImmutableDomConverter.convertDocument(underlyingNode());
        }

        @Override
        public GreenClarkNodes.Document toClarkNode() {
            return toGreenTreeNode().toGreenClarkNode();
        }

        @Override
        public boolean equals(Object other) {
            if (other instanceof Document otherDoc) {
                return otherDoc.underlyingNode().equals(underlyingNode());
            } else {
                return false;
            }
        }

        @Override
        public int hashCode() {
            return w3cDomNode.hashCode();
        }

        // In-place update of the URI
        public Document withUri(URI uri) {
            w3cDomNode.setDocumentURI(uri.toString());
            return this;
        }
    }

    public static final class Attribute implements Node {

        private final org.w3c.dom.Attr w3cDomNode;

        public Attribute(org.w3c.dom.Attr w3cDomNode) {
            PreconditionUtil.checkArgument(w3cDomNode.getNodeType() == org.w3c.dom.Node.ATTRIBUTE_NODE);
            this.w3cDomNode = w3cDomNode;
        }

        @Override
        public org.w3c.dom.Attr underlyingNode() {
            return w3cDomNode;
        }

        @Override
        public boolean isElement() {
            return false;
        }

        @Override
        public GreenNodes.Attribute toGreenTreeNode() {
            return new GreenNodes.Attribute(
                    extractQName(w3cDomNode),
                    w3cDomNode.getValue()
            );
        }

        @Override
        public GreenClarkNodes.Attribute toClarkNode() {
            return new GreenClarkNodes.Attribute(
                    extractQName(w3cDomNode),
                    w3cDomNode.getValue()
            );
        }

        @Override
        public boolean equals(Object other) {
            if (other instanceof Attribute otherAttr) {
                return otherAttr.underlyingNode().equals(underlyingNode());
            } else {
                return false;
            }
        }

        @Override
        public int hashCode() {
            return w3cDomNode.hashCode();
        }
    }

    public sealed interface CanBeChild extends Node permits Element, Text, Comment, ProcessingInstruction {
    }

    public static final class Element implements CanBeChild, ElementApi<Element> {

        private final org.w3c.dom.Element w3cDomNode;

        public Element(org.w3c.dom.Element w3cDomNode) {
            PreconditionUtil.checkArgument(w3cDomNode.getNodeType() == org.w3c.dom.Node.ELEMENT_NODE);
            this.w3cDomNode = w3cDomNode;
        }

        @Override
        public org.w3c.dom.Element underlyingNode() {
            return w3cDomNode;
        }

        @Override
        public boolean isElement() {
            return true;
        }

        @Override
        public GreenNodes.Element toGreenTreeNode() {
            // Recursive
            return new GreenNodes.Element(
                    elementName(),
                    attributes(),
                    namespaceScope(),
                    childNodeStream().map(Node::toGreenTreeNode).map(GreenNodes.Node::asCanBeChild).toList()
            );
        }

        @Override
        public GreenClarkNodes.Element toClarkNode() {
            // Recursive
            return new GreenClarkNodes.Element(
                    elementName(),
                    attributes(),
                    childNodeStream().map(Node::toClarkNode).map(GreenClarkNodes.Node::asCanBeChild).toList()
            );
        }

        @Override
        public QName elementName() {
            return extractQName(underlyingNode());
        }

        @Override
        public Map<QName, String> attributes() {
            NamedNodeMap namedNodeMap = underlyingNode().getAttributes();

            return IntStream.range(0, namedNodeMap.getLength())
                    .mapToObj(namedNodeMap::item)
                    .map(n -> (org.w3c.dom.Attr) n)
                    .map(n -> Map.entry(extractQName(n), n.getValue()))
                    .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
        }

        @Override
        public Optional<String> attributeOption(QName attrName) {
            return Optional.ofNullable(attributes().get(attrName));
        }

        @Override
        public String attribute(QName attrName) {
            return attributeOption(attrName).orElseThrow();
        }

        @Override
        public boolean hasOnlyTextChildren() {
            return childStream().allMatch(n -> n instanceof Text);
        }

        @Override
        public String text() {
            return childStream(n -> n instanceof Text)
                    .map(n -> (Text) n)
                    .map(Text::value)
                    .collect(Collectors.joining());
        }

        // Incorrect. May introduce prefixed namespace undeclarations.
        @Override
        public NamespaceScope namespaceScope() {
            Map<String, String> ns = new HashMap<>();

            QName elementName = elementName();
            if (!elementName.getNamespaceURI().equals(XMLConstants.DEFAULT_NS_PREFIX)) {
                ns.put(elementName.getPrefix(), elementName.getNamespaceURI());
            }

            Set<QName> attrNames = attributes().keySet();
            for (QName attrName : attrNames) {
                if (!attrName.getNamespaceURI().equals(XMLConstants.DEFAULT_NS_PREFIX)) {
                    ns.put(attrName.getPrefix(), attrName.getNamespaceURI());
                }
            }

            return NamespaceScope.from(ns);
        }

        @Override
        public Optional<URI> docUriOption() {
            return Optional.ofNullable(w3cDomNode.getOwnerDocument())
                    .flatMap(n -> Optional.ofNullable(n.getDocumentURI()))
                    .filter(u -> !u.isBlank())
                    .map(URI::create);
        }

        // Not implemented
        @Override
        public Optional<URI> baseUriOption() {
            return docUriOption();
        }

        public Stream<Node> childNodeStream() {
            return childStream();
        }

        @Override
        public Stream<Element> childElementStream() {
            return childNodeStream()
                    .filter(n -> n instanceof Element)
                    .map(n -> (Element) n);
        }

        @Override
        public Stream<Element> childElementStream(Predicate<? super Element> predicate) {
            return childElementStream().filter(predicate);
        }

        @Override
        public Stream<Element> descendantOrSelfElementStream() {
            return descendantOrSelfStream()
                    .filter(n -> n instanceof Element)
                    .map(n -> (Element) n);
        }

        @Override
        public Stream<Element> descendantOrSelfElementStream(Predicate<? super Element> predicate) {
            return descendantOrSelfElementStream().filter(predicate);
        }

        @Override
        public Stream<Element> descendantElementStream() {
            return descendantStream()
                    .filter(n -> n instanceof Element)
                    .map(n -> (Element) n);
        }

        @Override
        public Stream<Element> descendantElementStream(Predicate<? super Element> predicate) {
            return descendantElementStream().filter(predicate);
        }

        @Override
        public Stream<Element> topmostDescendantOrSelfElementStream(Predicate<? super Element> predicate) {
            return topmostDescendantOrSelfStream(n -> n instanceof Element e && predicate.test(e))
                    .map(n -> (Element) n);
        }

        @Override
        public Stream<Element> topmostDescendantElementStream(Predicate<? super Element> predicate) {
            return topmostDescendantStream(n -> n instanceof Element e && predicate.test(e))
                    .map(n -> (Element) n);
        }

        @Override
        public Optional<Element> parentElementOption() {
            return parentOption()
                    .filter(n -> n instanceof Element)
                    .map(n -> (Element) n);
        }

        @Override
        public Stream<Element> ancestorOrSelfElementStream() {
            return ancestorOrSelfStream()
                    .filter(n -> n instanceof Element)
                    .map(n -> (Element) n);
        }

        @Override
        public Stream<Element> ancestorOrSelfElementStream(Predicate<? super Element> predicate) {
            return ancestorOrSelfElementStream().filter(predicate);
        }

        @Override
        public Stream<Element> ancestorElementStream() {
            return ancestorStream()
                    .filter(n -> n instanceof Element)
                    .map(n -> (Element) n);
        }

        @Override
        public Stream<Element> ancestorElementStream(Predicate<? super Element> predicate) {
            return ancestorElementStream().filter(predicate);
        }

        @Override
        public boolean equals(Object other) {
            if (other instanceof Element otherElement) {
                return otherElement.underlyingNode().equals(underlyingNode());
            } else {
                return false;
            }
        }

        @Override
        public int hashCode() {
            return w3cDomNode.hashCode();
        }

        public static Optional<Element> optionallyFrom(org.w3c.dom.Node w3cDomNode) {
            if (w3cDomNode.getNodeType() == org.w3c.dom.Node.ELEMENT_NODE) {
                return Optional.of(new Element((org.w3c.dom.Element) w3cDomNode));
            } else {
                return Optional.empty();
            }
        }
    }

    public static final class Text implements CanBeChild {

        private final org.w3c.dom.Text w3cDomNode;

        public Text(org.w3c.dom.Text w3cDomNode) {
            PreconditionUtil.checkArgument(w3cDomNode.getNodeType() == org.w3c.dom.Node.TEXT_NODE || w3cDomNode.getNodeType() == org.w3c.dom.Node.CDATA_SECTION_NODE);
            this.w3cDomNode = w3cDomNode;
        }

        @Override
        public org.w3c.dom.Text underlyingNode() {
            return w3cDomNode;
        }

        // Is this correct?
        public String value() {
            return underlyingNode().getTextContent();
        }

        @Override
        public boolean isElement() {
            return false;
        }

        @Override
        public GreenNodes.Text toGreenTreeNode() {
            return new GreenNodes.Text(value());
        }

        @Override
        public GreenClarkNodes.Text toClarkNode() {
            return new GreenClarkNodes.Text(value());
        }

        @Override
        public boolean equals(Object other) {
            if (other instanceof Text otherText) {
                return otherText.underlyingNode().equals(underlyingNode());
            } else {
                return false;
            }
        }

        @Override
        public int hashCode() {
            return w3cDomNode.hashCode();
        }
    }

    public static final class Comment implements CanBeChild {

        private final org.w3c.dom.Comment w3cDomNode;

        public Comment(org.w3c.dom.Comment w3cDomNode) {
            PreconditionUtil.checkArgument(w3cDomNode.getNodeType() == org.w3c.dom.Node.COMMENT_NODE);
            this.w3cDomNode = w3cDomNode;
        }

        @Override
        public org.w3c.dom.Comment underlyingNode() {
            return w3cDomNode;
        }

        public String value() {
            return underlyingNode().getNodeValue();
        }

        @Override
        public boolean isElement() {
            return false;
        }

        @Override
        public GreenNodes.Comment toGreenTreeNode() {
            return new GreenNodes.Comment(value());
        }

        @Override
        public GreenClarkNodes.Comment toClarkNode() {
            return new GreenClarkNodes.Comment(value());
        }

        @Override
        public boolean equals(Object other) {
            if (other instanceof Comment otherComment) {
                return otherComment.underlyingNode().equals(underlyingNode());
            } else {
                return false;
            }
        }

        @Override
        public int hashCode() {
            return w3cDomNode.hashCode();
        }
    }

    public static final class ProcessingInstruction implements CanBeChild {

        private final org.w3c.dom.ProcessingInstruction w3cDomNode;

        public ProcessingInstruction(org.w3c.dom.ProcessingInstruction w3cDomNode) {
            PreconditionUtil.checkArgument(w3cDomNode.getNodeType() == org.w3c.dom.Node.PROCESSING_INSTRUCTION_NODE);
            this.w3cDomNode = w3cDomNode;
        }

        @Override
        public org.w3c.dom.ProcessingInstruction underlyingNode() {
            return w3cDomNode;
        }

        public String target() {
            return w3cDomNode.getTarget();
        }

        public String data() {
            return w3cDomNode.getData();
        }

        @Override
        public boolean isElement() {
            return false;
        }

        @Override
        public GreenNodes.ProcessingInstruction toGreenTreeNode() {
            return new GreenNodes.ProcessingInstruction(target(), data());
        }

        @Override
        public GreenClarkNodes.ProcessingInstruction toClarkNode() {
            return new GreenClarkNodes.ProcessingInstruction(target(), data());
        }

        @Override
        public boolean equals(Object other) {
            if (other instanceof ProcessingInstruction otherPi) {
                return otherPi.underlyingNode().equals(underlyingNode());
            } else {
                return false;
            }
        }

        @Override
        public int hashCode() {
            return w3cDomNode.hashCode();
        }
    }

    private static QName extractQName(org.w3c.dom.Node node) {
        return new QName(
                Optional.ofNullable(node.getNamespaceURI()).orElse(""),
                node.getLocalName(),
                Optional.ofNullable(node.getPrefix()).orElse("")
        );
    }
}
