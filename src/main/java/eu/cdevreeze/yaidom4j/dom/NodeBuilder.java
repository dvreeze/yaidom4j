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

package eu.cdevreeze.yaidom4j.dom;

import eu.cdevreeze.yaidom4j.annotation.Immutable;
import eu.cdevreeze.yaidom4j.core.NamespaceScope;
import eu.cdevreeze.yaidom4j.core.QNameFactory;
import eu.cdevreeze.yaidom4j.internal.PreconditionUtil;
import eu.cdevreeze.yaidom4j.queryapi.GreenTreeNodeApi;

import javax.xml.namespace.QName;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Green XML tree builders, unaware of parent nodes. These node trees are immutable, using "non-view unmodifiable collections".
 * <p>
 * The different node types are consistent with the XPath Data Model. Per node type the properties are
 * a small subset of those found in the XPath Data Model. For example, green trees do not know anything
 * about ancestor nodes, and typing information is absent.
 * <p>
 * This class should mainly be used for its friendly Node creation API. It is shamelessly copied, and adapted from
 * <a href="https://www.saxonica.com/html/documentation12/javadoc/net/sf/saxon/sapling/Saplings.html">Saxon Sapling</a>.
 * So credits go to <a href="https://www.saxonica.com">Saxonica</a> for that API. On the other hand,
 * yaidom4j already fits this API perfectly, because in essence it is roughly based on the XPath Data Model
 * information items (yet simplified), which deeply underlies the Saxon XML processor library.
 * <p>
 * These "node builders" may contain prefixed namespace undeclarations, which are not allowed in XML 1.0.
 * Yet once converting these node builders to {@link GreenNodes.Node} trees, those namespace undeclarations
 * are gone.
 *
 * @author Chris de Vreeze
 */
@Immutable
public sealed interface NodeBuilder extends GreenTreeNodeApi<NodeBuilder> permits CanBeChildBuilder, DocBuilder, AttributeBuilder, NamespaceBuilder {

    @Override
    default Stream<NodeBuilder> childStream(Predicate<? super NodeBuilder> predicate) {
        Objects.requireNonNull(predicate);

        return childStream().filter(predicate);
    }

    @Override
    default Stream<NodeBuilder> descendantOrSelfStream() {
        Stream<NodeBuilder> selfStream = Stream.of(this);
        // Recursion
        return Stream.concat(selfStream, childStream().flatMap(NodeBuilder::descendantOrSelfStream));
    }

    @Override
    default Stream<NodeBuilder> descendantOrSelfStream(Predicate<? super NodeBuilder> predicate) {
        Objects.requireNonNull(predicate);

        return descendantOrSelfStream().filter(predicate);
    }

    @Override
    default Stream<NodeBuilder> descendantStream() {
        return childStream().flatMap(NodeBuilder::descendantOrSelfStream);
    }

    @Override
    default Stream<NodeBuilder> descendantStream(Predicate<? super NodeBuilder> predicate) {
        Objects.requireNonNull(predicate);

        return descendantStream().filter(predicate);
    }

    @Override
    default Stream<NodeBuilder> topmostDescendantOrSelfStream(Predicate<? super NodeBuilder> predicate) {
        Objects.requireNonNull(predicate);

        if (predicate.test(this)) {
            return Stream.of(this);
        } else {
            // Recursion
            return childStream().flatMap(che -> che.topmostDescendantOrSelfStream(predicate));
        }
    }

    @Override
    default Stream<NodeBuilder> topmostDescendantStream(Predicate<? super NodeBuilder> predicate) {
        Objects.requireNonNull(predicate);

        return childStream().flatMap(che -> che.topmostDescendantOrSelfStream(predicate));
    }

    /**
     * Returns {@code build(NamespaceScope.empty())}.
     */
    default GreenNodes.Node build() {
        return build(NamespaceScope.empty());
    }

    /**
     * Creates an equivalent {@link GreenNodes.Node} from this node builder.
     * The resulting tree is guaranteed to have no prefixed namespace un-declarations, which are not
     * allowed in XML 1.0. The parameter parent {@link NamespaceScope} is used to prevent prefixed namespace
     * undeclarations, through method {@link ElementBuilder#withParentScopeIgnoringDefaultNS(NamespaceScope)},
     * passing the parameter parent scope.
     * <p>
     * For large node builder trees this can be an expensive operation.
     */
    GreenNodes.Node build(NamespaceScope parentScopeIgnoringDefaultNS);

    @Override
    default Optional<NodeBuilder> navigate(List<Integer> nodeNavigationPath) {
        if (nodeNavigationPath.isEmpty()) {
            return Optional.of(this);
        } else {
            int step = nodeNavigationPath.getFirst();
            List<Integer> remainingNodePath = nodeNavigationPath.stream().skip(1).toList();

            PreconditionUtil.checkArgument(step >= 0);
            Optional<NodeBuilder> nextNodeOption = this.childStream().skip(step).findFirst();
            // Recursion
            return nextNodeOption.flatMap(node -> node.navigate(remainingNodePath));
        }
    }

    default NodeBuilder asNodeBuilder() {
        return this;
    }

    default CanBeChildBuilder asCanBeChildBuilder() {
        return (CanBeChildBuilder) this;
    }

    default ElementBuilder asElementBuilder() {
        return (ElementBuilder) this;
    }

    default boolean isElementBuilder() {
        return this instanceof ElementBuilder;
    }

    static NodeBuilder of(GreenNodes.Node node) {
        return switch (node) {
            case GreenNodes.Element e -> new ElementBuilder(
                    e.name(),
                    e.attributes(),
                    e.namespaceScope(),
                    e.childStream().map(NodeBuilder::of).map(NodeBuilder::asCanBeChildBuilder).toList()
            );
            case GreenNodes.Text t -> new TextBuilder(t.value());
            case GreenNodes.Document d -> new DocBuilder(
                    d.uriOption(),
                    d.childStream().map(NodeBuilder::of).map(NodeBuilder::asCanBeChildBuilder).toList()
            );
            case GreenNodes.Attribute a -> new AttributeBuilder(a.name(), a.value());
            case GreenNodes.Namespace ns -> new NamespaceBuilder(ns.prefix(), ns.namespaceUri());
            case GreenNodes.Comment c -> new CommentBuilder(c.value());
            case GreenNodes.ProcessingInstruction pi -> new ProcessingInstructionBuilder(pi.target(), pi.data());
        };
    }

    // Node creation API

    static DocBuilder doc(List<CanBeChildBuilder> children) {
        return new DocBuilder(Optional.empty(), List.copyOf(children));
    }

    static DocBuilder doc(URI docUri, List<CanBeChildBuilder> children) {
        return new DocBuilder(Optional.of(docUri), List.copyOf(children));
    }

    static DocBuilder doc(ElementBuilder docElement) {
        return new DocBuilder(Optional.empty(), List.of(docElement));
    }

    static DocBuilder doc(URI docUri, ElementBuilder docElement) {
        return new DocBuilder(Optional.of(docUri), List.of(docElement));
    }

    /**
     * Creates an empty Element node. If the element name has a namespace, the prefix and namespace
     * make up the one-element namespace scope of the created element. Otherwise, the namespace scope
     * of the element is empty.
     * <p>
     * Note that during element builder tree construction prefixed namespace undeclarations may occur.
     * Once converting them to {@link GreenNodes.Element} trees, those namespace undeclarations are gone.
     */
    static ElementBuilder elem(QName name) {
        return new ElementBuilder(
                name,
                Map.of(),
                name.getNamespaceURI().isEmpty() ?
                        NamespaceScope.empty() :
                        NamespaceScope.of(name.getPrefix(), name.getNamespaceURI()),
                List.of()
        );
    }

    /**
     * Creates an empty Element node, delegating to {@link NodeBuilder#elem(QName)}.
     */
    static ElementBuilder elem(String namespaceUri, String localName, String prefix) {
        return elem(new QName(namespaceUri, localName, prefix));
    }

    /**
     * Creates an empty Element node with a no-namespace name.
     */
    static ElementBuilder elem(String noNamespaceName) {
        return elem(new QName(noNamespaceName));
    }

    static TextBuilder text(String value) {
        return new TextBuilder(value);
    }

    static CommentBuilder comment(String value) {
        return new CommentBuilder(value);
    }

    static ProcessingInstructionBuilder pi(String target, String data) {
        return new ProcessingInstructionBuilder(target, data);
    }

    static NodeFactory nodeFactory(QNameFactory qNameFactory) {
        return new NodeFactory(qNameFactory);
    }

    class NodeFactory {

        private final QNameFactory qnameFactory;

        public NodeFactory(QNameFactory qnameFactory) {
            this.qnameFactory = qnameFactory;
        }

        public DocBuilder doc(List<CanBeChildBuilder> children) {
            return new DocBuilder(Optional.empty(), List.copyOf(children));
        }

        public DocBuilder doc(URI docUri, List<CanBeChildBuilder> children) {
            return new DocBuilder(Optional.of(docUri), List.copyOf(children));
        }

        public DocBuilder doc(ElementBuilder docElement) {
            return new DocBuilder(Optional.empty(), List.of(docElement));
        }

        public DocBuilder doc(URI docUri, ElementBuilder docElement) {
            return new DocBuilder(Optional.of(docUri), List.of(docElement));
        }

        /**
         * Creates an empty Element node. If the element name has a namespace, the prefix and namespace
         * make up the one-element namespace scope of the created element. Otherwise, the namespace scope
         * of the element is empty.
         * <p>
         * Note that during element builder tree construction prefixed namespace undeclarations may occur.
         * Once converting them to {@link GreenNodes.Element} trees, those namespace undeclarations are gone.
         */
        public ElementBuilder elem(QName name) {
            return new ElementBuilder(
                    name,
                    Map.of(),
                    name.getNamespaceURI().isEmpty() ?
                            NamespaceScope.empty() :
                            NamespaceScope.of(name.getPrefix(), name.getNamespaceURI()),
                    List.of()
            );
        }

        /**
         * Creates an empty Element node, delegating to {@link NodeBuilder.NodeFactory#elem(QName)}.
         */
        public ElementBuilder elem(String namespaceUri, String localName, String prefix) {
            return elem(qnameFactory.qname(namespaceUri, localName, prefix));
        }

        /**
         * Creates an empty Element node with a no-namespace name.
         */
        public ElementBuilder elem(String noNamespaceName) {
            return elem(qnameFactory.qname(noNamespaceName));
        }

        public TextBuilder text(String value) {
            return new TextBuilder(value);
        }

        public CommentBuilder comment(String value) {
            return new CommentBuilder(value);
        }

        public ProcessingInstructionBuilder pi(String target, String data) {
            return new ProcessingInstructionBuilder(target, data);
        }
    }
}
