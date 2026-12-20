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

package eu.cdevreeze.yaidom4j.io;

import module java.base;
import module java.xml;
import eu.cdevreeze.yaidom4j.core.QNameFactory;
import eu.cdevreeze.yaidom4j.dom.Document;
import eu.cdevreeze.yaidom4j.jaxp.SaxParsers;

/**
 * Simple utility to parse input XML into immutable Documents, offering a fluent API.
 * <p>
 * Do not use this utility when the parsed documents take too much memory.
 * <p>
 * Example code:
 * {@snippet :
 * import eu.cdevreeze.yaidom4j.dom.Document;
 *
 * DocumentParser docParser = DocumentParsers.builder().removingInterElementWhitespace().build();
 * Document doc = docParser.parse(new InputSource(url.openStream()));
 *}
 *
 * @author Chris de Vreeze
 */
public class DocumentParsers {

    private DocumentParsers() {
    }

    public static Builder builder(SAXParserFactory saxParserFactory) {
        return new Builder(saxParserFactory);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private final SAXParserFactory saxParserFactory;
        private boolean removeInterElementWhitespace;
        private QNameFactory qNameFactory = new QNameFactory.FallbackQNameFactory();

        public Builder(SAXParserFactory saxParserFactory) {
            this.saxParserFactory = saxParserFactory;
        }

        public Builder() {
            this(SaxParsers.newNonValidatingSaxParserFactory());
        }

        public Builder removingInterElementWhitespace() {
            this.removeInterElementWhitespace = true;
            return this;
        }

        public Builder qNameFactory(QNameFactory qNameFactory) {
            this.qNameFactory = qNameFactory;
            return this;
        }

        public DocumentParser build() {
            return new DefaultDocumentParser(saxParserFactory, removeInterElementWhitespace, qNameFactory);
        }
    }

    public static DocumentParser instance() {
        return builder().build();
    }

    public static final class DefaultDocumentParser implements DocumentParser {

        private final SAXParserFactory saxParserFactory;
        private final boolean removeInterElementWhitespace;
        private final QNameFactory qNameFactory;

        public DefaultDocumentParser(SAXParserFactory saxParserFactory, boolean removeInterElementWhitespace, QNameFactory qNameFactory) {
            this.saxParserFactory = saxParserFactory;
            this.removeInterElementWhitespace = removeInterElementWhitespace;
            this.qNameFactory = qNameFactory;
        }

        public Document parse(InputSource inputSource) {
            DocumentProducingSaxHandler saxHandler = new DocumentProducingSaxHandler(qNameFactory);
            Optional<URI> optDocUri = Optional.ofNullable(inputSource.getSystemId()).map(URI::create);
            SaxParsers.parse(inputSource, saxHandler, saxParserFactory);
            Document rawDoc = saxHandler.resultingDocument();
            Document doc = removeInterElementWhitespace ? rawDoc.removeInterElementWhitespace() : rawDoc;
            return optDocUri.map(doc::withUri).orElse(doc);
        }

        public Document parse(URI inputFile) {
            try {
                InputSource is = new InputSource(inputFile.toURL().openStream());
                is.setSystemId(inputFile.toString());
                return parse(is);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
