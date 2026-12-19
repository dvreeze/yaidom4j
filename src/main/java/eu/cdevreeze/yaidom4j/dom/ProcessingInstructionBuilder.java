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

import eu.cdevreeze.yaidom4j.core.NamespaceScope;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * Processing instruction builder. See {@link NodeBuilder}.
 *
 * @author Chris de Vreeze
 */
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
