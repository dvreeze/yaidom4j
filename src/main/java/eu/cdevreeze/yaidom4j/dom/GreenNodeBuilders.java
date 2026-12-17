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

import module java.base;
import module java.xml;
import eu.cdevreeze.yaidom4j.annotation.Immutable;
import eu.cdevreeze.yaidom4j.core.NamespaceScope;
import eu.cdevreeze.yaidom4j.internal.PreconditionUtil;
import eu.cdevreeze.yaidom4j.queryapi.GreenTreeElementApi;
import eu.cdevreeze.yaidom4j.queryapi.GreenTreeNodeApi;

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
 * Ignoring well-formedness of elements, it is possible to create element trees that are not namespace-well-formed
 * in XML 1.0. After all, undeclaring namespace prefixes is not allowed in XML 1.0, but this is not enforced
 * when building an element tree using this {@link NodeBuilder} API. It is guaranteed, though, that the own element name
 * and its attribute names are allowed by the in-scope namespaces of the element. When calling method
 * {@link NodeBuilder#build}, the resulting {@link GreenNodes.Node} is guaranteed not to have any prefixed
 * namespace undeclarations.
 *
 * @author Chris de Vreeze
 */
public class GreenNodeBuilders {

    private GreenNodeBuilders() {
        // Non-instantiable
    }

    @Immutable
    public sealed interface NodeBuilder extends GreenTreeNodeApi<NodeBuilder> permits CanBeChildBuilder, DocumentBuilder, AttributeBuilder, NamespaceBuilder {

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
         * Returns `build(NamespaceScope.empty())`.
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
                case GreenNodes.Document d -> new DocumentBuilder(
                        d.uriOption(),
                        d.childStream().map(NodeBuilder::of).map(NodeBuilder::asCanBeChildBuilder).toList()
                );
                case GreenNodes.Attribute a -> new AttributeBuilder(a.name(), a.value());
                case GreenNodes.Namespace ns -> new NamespaceBuilder(ns.prefix(), ns.namespaceUri());
                case GreenNodes.Comment c -> new CommentBuilder(c.value());
                case GreenNodes.ProcessingInstruction pi -> new ProcessingInstructionBuilder(pi.target(), pi.data());
            };
        }
    }

    public record DocumentBuilder(Optional<URI> uriOption, List<CanBeChildBuilder> children) implements NodeBuilder {

        public DocumentBuilder {
            children = List.copyOf(children);

            Objects.requireNonNull(uriOption);

            PreconditionUtil.checkArgument(
                    children.stream().filter(NodeBuilder::isElementBuilder).count() == 1
            );
        }

        @Override
        public Stream<NodeBuilder> childStream() {
            return children.stream().map(n -> n);
        }

        public DocumentBuilder withUri(URI uri) {
            return new DocumentBuilder(Optional.of(uri), children);
        }

        public ElementBuilder documentElement() {
            return childStream().filter(NodeBuilder::isElementBuilder)
                    .map(NodeBuilder::asElementBuilder)
                    .findFirst()
                    .orElseThrow();
        }

        /**
         * Removes all inter-element whitespace, through the equally named method on the document element.
         */
        public DocumentBuilder removeInterElementWhitespace() {
            return new DocumentBuilder(
                    uriOption(),
                    children().stream()
                            .map(ch -> {
                                if (ch instanceof ElementBuilder e) {
                                    return e.removeInterElementWhitespace();
                                } else {
                                    return ch;
                                }
                            })
                            .toList()
            );
        }

        @Override
        public GreenNodes.Document build() {
            return (GreenNodes.Document) NodeBuilder.super.build();
        }

        @Override
        public GreenNodes.Document build(NamespaceScope parentScopeIgnoringDefaultNS) {
            return new GreenNodes.Document(
                    uriOption,
                    children.stream()
                            .map(ch -> ch.build(parentScopeIgnoringDefaultNS).asCanBeChild())
                            .toList()
            );
        }

        public static DocumentBuilder of(ElementBuilder element) {
            return new DocumentBuilder(Optional.empty(), List.of(element));
        }

        public static DocumentBuilder of(GreenNodes.Document doc) {
            return new DocumentBuilder(
                    doc.uriOption(),
                    doc.childStream().map(NodeBuilder::of).map(NodeBuilder::asCanBeChildBuilder).toList()
            );
        }
    }

    public record AttributeBuilder(QName name, String value) implements NodeBuilder {

        public AttributeBuilder {
            Objects.requireNonNull(name);
            Objects.requireNonNull(value);
        }

        @Override
        public Stream<NodeBuilder> childStream() {
            return Stream.empty();
        }

        @Override
        public GreenNodes.Attribute build() {
            return (GreenNodes.Attribute) NodeBuilder.super.build();
        }

        @Override
        public GreenNodes.Attribute build(NamespaceScope parentScopeIgnoringDefaultNS) {
            return new GreenNodes.Attribute(name, value);
        }

        public static AttributeBuilder of(GreenNodes.Attribute attr) {
            return new AttributeBuilder(attr.name(), attr.value());
        }
    }

    public record NamespaceBuilder(String prefix, String namespaceUri) implements NodeBuilder {

        public NamespaceBuilder {
            Objects.requireNonNull(prefix);
            Objects.requireNonNull(namespaceUri);
        }

        @Override
        public Stream<NodeBuilder> childStream() {
            return Stream.empty();
        }

        @Override
        public GreenNodes.Namespace build() {
            return (GreenNodes.Namespace) NodeBuilder.super.build();
        }

        @Override
        public GreenNodes.Node build(NamespaceScope parentScopeIgnoringDefaultNS) {
            return new GreenNodes.Namespace(prefix, namespaceUri);
        }

        public static NamespaceBuilder of(GreenNodes.Namespace namespace) {
            return new NamespaceBuilder(namespace.prefix(), namespace.namespaceUri());
        }
    }

    public sealed interface CanBeChildBuilder extends NodeBuilder permits ElementBuilder, TextBuilder, CommentBuilder, ProcessingInstructionBuilder {
    }

    public record TextBuilder(String value) implements CanBeChildBuilder {

        public TextBuilder {
            Objects.requireNonNull(value);
        }

        @Override
        public Stream<NodeBuilder> childStream() {
            return Stream.empty();
        }

        @Override
        public GreenNodes.Text build() {
            return (GreenNodes.Text) CanBeChildBuilder.super.build();
        }

        @Override
        public GreenNodes.Text build(NamespaceScope parentScopeIgnoringDefaultNS) {
            return new GreenNodes.Text(value);
        }

        public static TextBuilder of(GreenNodes.Text text) {
            return new TextBuilder(text.value());
        }
    }

    public record CommentBuilder(String value) implements CanBeChildBuilder {

        public CommentBuilder {
            Objects.requireNonNull(value);
        }

        @Override
        public Stream<NodeBuilder> childStream() {
            return Stream.empty();
        }

        @Override
        public GreenNodes.Comment build() {
            return (GreenNodes.Comment) CanBeChildBuilder.super.build();
        }

        @Override
        public GreenNodes.Comment build(NamespaceScope parentScopeIgnoringDefaultNS) {
            return new GreenNodes.Comment(value);
        }

        public static CommentBuilder of(GreenNodes.Comment comment) {
            return new CommentBuilder(comment.value());
        }
    }

    public record ProcessingInstructionBuilder(String target, String data) implements CanBeChildBuilder {

        public ProcessingInstructionBuilder {
            Objects.requireNonNull(target);
            Objects.requireNonNull(data);
        }

        @Override
        public Stream<NodeBuilder> childStream() {
            return Stream.empty();
        }

        @Override
        public GreenNodes.ProcessingInstruction build() {
            return (GreenNodes.ProcessingInstruction) CanBeChildBuilder.super.build();
        }

        @Override
        public GreenNodes.ProcessingInstruction build(NamespaceScope parentScopeIgnoringDefaultNS) {
            return new GreenNodes.ProcessingInstruction(target, data);
        }

        public static ProcessingInstructionBuilder of(GreenNodes.ProcessingInstruction pi) {
            return new ProcessingInstructionBuilder(pi.target(), pi.data());
        }
    }

    public record ElementBuilder(
            QName name,
            Map<QName, String> attributes,
            NamespaceScope namespaceScope,
            List<CanBeChildBuilder> children
    ) implements CanBeChildBuilder, GreenTreeElementApi<ElementBuilder> {

        public ElementBuilder {
            // We want immutable collections of attributes and child nodes
            attributes = Map.copyOf(attributes);
            children = List.copyOf(children);

            Objects.requireNonNull(name);
            Objects.requireNonNull(namespaceScope);

            PreconditionUtil.checkArgument(
                    namespaceScope.allowsElementName(name),
                    String.format("Name '%s' not allowed by NamespaceScope %s", name, namespaceScope)
            );

            PreconditionUtil.checkArgument(attributes.keySet().stream().allMatch(namespaceScope::allowsAttributeName));
        }

        @Override
        public QName elementName() {
            return name;
        }

        @Override
        public Optional<String> attributeOption(QName attrName) {
            Objects.requireNonNull(attrName);

            return Optional.ofNullable(attributes().get(attrName));
        }

        @Override
        public String attribute(QName attrName) {
            Objects.requireNonNull(attrName);

            return attributeOption(attrName).orElseThrow();
        }

        @Override
        public String text() {
            return childStream(n -> n instanceof TextBuilder)
                    .map(n -> (TextBuilder) n)
                    .map(TextBuilder::value)
                    .collect(Collectors.joining());
        }

        @Override
        public Stream<ElementBuilder> childElementStream() {
            return childStream().filter(NodeBuilder::isElementBuilder).map(NodeBuilder::asElementBuilder);
        }

        @Override
        public Stream<ElementBuilder> childElementStream(Predicate<? super ElementBuilder> predicate) {
            Objects.requireNonNull(predicate);

            return childElementStream().filter(predicate);
        }

        @Override
        public Stream<ElementBuilder> descendantOrSelfElementStream() {
            Stream<ElementBuilder> selfStream = Stream.of(this);
            // Recursion
            return Stream.concat(
                    selfStream,
                    childElementStream().flatMap(ElementBuilder::descendantOrSelfElementStream)
            );
        }

        @Override
        public Stream<ElementBuilder> descendantOrSelfElementStream(Predicate<? super ElementBuilder> predicate) {
            Objects.requireNonNull(predicate);

            return descendantOrSelfElementStream().filter(predicate);
        }

        @Override
        public Stream<ElementBuilder> descendantElementStream() {
            return childElementStream().flatMap(ElementBuilder::descendantOrSelfElementStream);
        }

        @Override
        public Stream<ElementBuilder> descendantElementStream(Predicate<? super ElementBuilder> predicate) {
            Objects.requireNonNull(predicate);

            return descendantElementStream().filter(predicate);
        }

        @Override
        public Stream<ElementBuilder> topmostDescendantOrSelfElementStream(Predicate<? super ElementBuilder> predicate) {
            Objects.requireNonNull(predicate);

            if (predicate.test(this)) {
                return Stream.of(this);
            } else {
                // Recursion
                return childElementStream().flatMap(che -> che.topmostDescendantOrSelfElementStream(predicate));
            }
        }

        @Override
        public Stream<ElementBuilder> topmostDescendantElementStream(Predicate<? super ElementBuilder> predicate) {
            Objects.requireNonNull(predicate);

            return childElementStream().flatMap(che -> che.topmostDescendantOrSelfElementStream(predicate));
        }

        @Override
        public Stream<NodeBuilder> childStream() {
            return children.stream().map(n -> n);
        }

        public List<NamespaceBuilder> namespaceNodes() {
            return List.copyOf(
                    namespaceScope().completeInScopeNamespaces()
                            .entrySet()
                            .stream()
                            .map(kv -> new NamespaceBuilder(kv.getKey(), kv.getValue()))
                            .toList()
            );
        }

        public List<AttributeBuilder> attributeNodes() {
            return List.copyOf(
                    attributes.entrySet()
                            .stream()
                            .map(kv -> new AttributeBuilder(kv.getKey(), kv.getValue()))
                            .toList()
            );
        }

        /**
         * Functionally updates the name of this element.
         * <p>
         * When calling this function, make sure to first add a namespace binding if needed.
         * The safest way to do that is calling method {@link ElementBuilder#withParentScopeIgnoringDefaultNS(NamespaceScope)},
         * if the parameter name's prefix has not already been bound to another namespace.
         */
        public ElementBuilder withName(QName newName) {
            return new ElementBuilder(newName, attributes(), namespaceScope(), children());
        }

        /**
         * Functionally updates this element by replacing the collection of child nodes.
         * <p>
         * When calling this function, take care to align the in-scope namespaces in order to
         * prevent invalid XML 1.0 from being created. After all, prefixed namespace undeclarations
         * are not allowed in XML 1.0.
         */
        public ElementBuilder withChildren(List<CanBeChildBuilder> newChildren) {
            return new ElementBuilder(
                    name(),
                    attributes(),
                    namespaceScope(),
                    List.copyOf(newChildren)
            );
        }

        public ElementBuilder plusChild(CanBeChildBuilder newChild) {
            return withChildren(
                    Stream.concat(children.stream(), Stream.of(newChild)).toList()
            );
        }

        public ElementBuilder plusChildren(List<CanBeChildBuilder> newChildren) {
            return withChildren(
                    Stream.concat(children.stream(), newChildren.stream()).toList()
            );
        }

        /**
         * Convenience method to set a Text child as the only child node
         */
        public ElementBuilder withText(String textValue) {
            return withChildren(List.of(new TextBuilder(textValue)));
        }

        /**
         * Convenience method to add a Text child
         */
        public ElementBuilder plusText(String textValue) {
            return plusChild(new TextBuilder(textValue));
        }

        /**
         * Functionally updates this element by replacing the collection of attributes.
         * <p>
         * For prefixed attributes, take care to use only prefixes that are in scope.
         */
        public ElementBuilder withAttributes(Map<QName, String> newAttributes) {
            return new ElementBuilder(
                    name(),
                    Map.copyOf(newAttributes),
                    namespaceScope(),
                    children()
            );
        }

        public ElementBuilder plusAttribute(QName attrName, String attrValue) {
            Map<QName, String> newAttributes = new HashMap<>(attributes());
            newAttributes.put(attrName, attrValue);
            return withAttributes(Map.copyOf(newAttributes));
        }

        public ElementBuilder transformChildElements(UnaryOperator<ElementBuilder> f) {
            return withChildren(
                    children.stream().map(ch ->
                            switch (ch) {
                                case ElementBuilder e -> f.apply(e);
                                default -> ch;
                            }
                    ).toList()
            );
        }

        public ElementBuilder transformDescendantOrSelfElements(UnaryOperator<ElementBuilder> f) {
            // Recursion
            ElementBuilder descendantResult =
                    transformChildElements(che -> che.transformDescendantOrSelfElements(f));
            return f.apply(descendantResult);
        }

        public ElementBuilder transformDescendantElements(UnaryOperator<ElementBuilder> f) {
            return transformChildElements(che -> che.transformDescendantOrSelfElements(f));
        }

        public ElementBuilder transformSelfElement(UnaryOperator<ElementBuilder> f) {
            return f.apply(this);
        }

        @Override
        public GreenNodes.Element build() {
            return (GreenNodes.Element) CanBeChildBuilder.super.build();
        }

        @Override
        public GreenNodes.Element build(NamespaceScope parentScopeIgnoringDefaultNS) {
            NamespaceScope newScope = parentScopeIgnoringDefaultNS.withoutDefaultNamespace()
                    .resolve(this.namespaceScope.inScopeNamespaces());

            // Recursion
            return new GreenNodes.Element(
                    name(),
                    attributes(),
                    newScope,
                    childStream()
                            .map(ch -> ch.build(newScope))
                            .map(GreenNodes.Node::asCanBeChild)
                            .toList()
            );
        }

        // Custom element transformations

        /**
         * Returns the "same element", except that there are no prefixed namespace un-declarations
         * (which are not allowed in XML 1.0), and the given parent scope (without its default
         * namespace, if any) is taken as the "starting point". If this element is valid in XML 1.0,
         * then this element and its descendant elements will (functionally) get the extra (non-empty)
         * prefixes in the parent scope that do not conflict with the element's own namespace scope.
         */
        public ElementBuilder withParentScopeIgnoringDefaultNS(NamespaceScope parentScope) {
            NamespaceScope newScope =
                    parentScope.withoutDefaultNamespace().resolve(namespaceScope().inScopeNamespaces());

            // The namespace scope additions are completely safe:
            PreconditionUtil.checkArgument(namespaceScope().subScopeOf(newScope));
            PreconditionUtil.checkArgument(namespaceScope().defaultNamespaceOption().equals(newScope.defaultNamespaceOption()));

            // Recursion
            return new ElementBuilder(name(), attributes(), newScope, children())
                    .transformChildElements(che -> che.withParentScopeIgnoringDefaultNS(newScope));
        }

        public ElementBuilder removeInterElementWhitespace() {
            // Naive implementation
            boolean hasElementChild = children.stream().anyMatch(NodeBuilder::isElementBuilder);
            boolean hasOnlyInterElementWhitespaceTextChildren = hasElementChild &&
                    children.stream().allMatch(ch -> !(ch instanceof TextBuilder(String value)) || value.isBlank());

            List<CanBeChildBuilder> filteredChildren =
                    hasOnlyInterElementWhitespaceTextChildren ?
                            children.stream().filter(ch -> !(ch instanceof TextBuilder)).toList() :
                            children;

            return withChildren(
                    filteredChildren.stream()
                            .map(ch -> {
                                if (ch instanceof ElementBuilder che) {
                                    // Recursion
                                    return che.removeInterElementWhitespace();
                                } else {
                                    return ch;
                                }
                            })
                            .toList()
            );
        }

        // Factories

        public static ElementBuilder of(GreenNodes.Element element) {
            return new ElementBuilder(
                    element.name(),
                    element.attributes(),
                    element.namespaceScope(),
                    element.childStream().map(NodeBuilder::of).map(NodeBuilder::asCanBeChildBuilder).toList()
            );
        }

        // Element predicates

        public static Predicate<ElementBuilder> hasName(QName name) {
            return e -> e.name().equals(name);
        }

        public static Predicate<ElementBuilder> hasName(String namespace, String localName) {
            return e -> e.name().getNamespaceURI().equals(namespace) && e.name().getLocalPart().equals(localName);
        }

        public static Predicate<ElementBuilder> hasName(String noNamespaceName) {
            return hasName(XMLConstants.NULL_NS_URI, noNamespaceName);
        }

        public static Predicate<ElementBuilder> hasLocalName(String localName) {
            return e -> e.name().getLocalPart().equals(localName);
        }

        public static Predicate<ElementBuilder> hasAttributeWithName(QName attrName) {
            return e -> e.attributeOption(attrName).isPresent();
        }

        public static Predicate<ElementBuilder> hasAttributeWithName(String attrNamespace, String attrLocalName) {
            return hasAttributeWithName(new QName(attrNamespace, attrLocalName));
        }

        public static Predicate<ElementBuilder> hasAttributeWithName(String attrNoNamespaceName) {
            return hasAttributeWithName(new QName(attrNoNamespaceName));
        }

        public static Predicate<ElementBuilder> hasAttributeValue(QName attrName, Predicate<String> attrValuePredicate) {
            return e -> e.attributes().entrySet().stream()
                    .anyMatch(kv -> kv.getKey().equals(attrName) && attrValuePredicate.test(kv.getValue()));
        }

        public static Predicate<ElementBuilder> hasAttributeValue(String attrNamespace, String attrLocalName, Predicate<String> attrValuePredicate) {
            return hasAttributeValue(new QName(attrNamespace, attrLocalName), attrValuePredicate);
        }

        public static Predicate<ElementBuilder> hasAttributeValue(String attrNoNamespaceName, Predicate<String> attrValuePredicate) {
            return hasAttributeValue(new QName(attrNoNamespaceName), attrValuePredicate);
        }

        public static Predicate<ElementBuilder> hasAttributeValue(QName attrName, String attrValue) {
            return hasAttributeValue(attrName, s -> s.equals(attrValue));
        }

        public static Predicate<ElementBuilder> hasAttributeValue(String attrNamespace, String attrLocalName, String attrValue) {
            return hasAttributeValue(new QName(attrNamespace, attrLocalName), attrValue);
        }

        public static Predicate<ElementBuilder> hasAttributeValue(String attrNoNamespaceName, String attrValue) {
            return hasAttributeValue(new QName(attrNoNamespaceName), attrValue);
        }

        public static Predicate<ElementBuilder> hasOnlyText(Predicate<String> textPredicate) {
            return e -> e.children().stream().allMatch(ch -> ch instanceof TextBuilder) &&
                    textPredicate.test(e.text());
        }

        public static Predicate<ElementBuilder> hasOnlyText(String text) {
            return hasOnlyText(s -> s.equals(text));
        }

        public static Predicate<ElementBuilder> hasOnlyTextAfterStripping(String text) {
            return hasOnlyText(s -> s.strip().equals(text));
        }
    }

    // Node creation API

    public static DocumentBuilder doc() {
        return new DocumentBuilder(Optional.empty(), List.of());
    }

    public static DocumentBuilder doc(URI docUri) {
        return new DocumentBuilder(Optional.of(docUri), List.of());
    }

    /**
     * Creates an empty Element node. If the element name has a namespace, the prefix and namespace
     * make up the one-element namespace scope of the created element. Otherwise, the namespace scope
     * of the element is empty.
     * <p>
     * Consider calling {@link ElementBuilder#withParentScopeIgnoringDefaultNS(NamespaceScope)} on the result
     * to safely add prefix-namespace bindings.
     */
    public static ElementBuilder elem(QName name) {
        return new ElementBuilder(
                name,
                Map.of(),
                name.getNamespaceURI().isEmpty() ?
                        NamespaceScope.empty() :
                        NamespaceScope.of(name.getPrefix(), name.getNamespaceURI()),
                List.of()
        );
    }

    public static ElementBuilder elem(String noNamespaceName) {
        return elem(new QName(noNamespaceName));
    }

    public static TextBuilder text(String value) {
        return new TextBuilder(value);
    }

    public static CommentBuilder comment(String value) {
        return new CommentBuilder(value);
    }

    public static ProcessingInstructionBuilder pi(String target, String data) {
        return new ProcessingInstructionBuilder(target, data);
    }
}
