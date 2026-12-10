package works.magrathea.git.web.experience.adapter;

import java.io.StringWriter;
import java.net.URI;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BranchFeed;

/** RSS 2.0 presentation of an already authorized and bounded branch snapshot. */
final class BranchFeedXml {
    private BranchFeedXml() {}

    static String render(URI origin, String path, BranchFeed feed) {
        String base = origin.resolve("/#/repositories/" + feed.repositoryId()).toASCIIString();
        var output = new StringWriter();
        try {
            XMLStreamWriter xml = XMLOutputFactory.newFactory().createXMLStreamWriter(output);
            try {
                xml.writeStartDocument("UTF-8", "1.0");
                xml.writeStartElement("rss");
                xml.writeAttribute("version", "2.0");
                xml.writeStartElement("channel");
                element(xml, "title", path + " · " + feed.ref());
                element(xml, "link", base + "/revision/" + feed.tip() + "/commits");
                element(xml, "description", "Latest commits reachable from " + feed.ref());
                for (var commit : feed.commits()) {
                    xml.writeStartElement("item");
                    String link = base + "/commits/" + commit.objectId();
                    String title = commit.metadata().map(value -> value.title()).filter(value -> !value.isBlank()).orElse(commit.objectId());
                    element(xml, "title", title);
                    element(xml, "link", link);
                    element(xml, "guid", link);
                    if (commit.metadata().isPresent()) {
                        var instant = Instant.parse(commit.metadata().get().committedAt());
                        element(xml, "pubDate", DateTimeFormatter.RFC_1123_DATE_TIME.format(instant.atZone(ZoneOffset.UTC)));
                    }
                    xml.writeEndElement();
                }
                xml.writeEndElement();
                xml.writeEndElement();
                xml.writeEndDocument();
            } finally {
                xml.close();
            }
            return output.toString();
        } catch (XMLStreamException failure) {
            throw new IllegalStateException("Unable to serialize branch feed", failure);
        }
    }

    private static void element(XMLStreamWriter xml, String name, String value) throws XMLStreamException {
        StringBuilder legal = new StringBuilder();
        value.codePoints().forEach(cp -> legal.appendCodePoint(cp == 9 || cp == 10 || cp == 13 || cp >= 32 && cp <= 0xd7ff
                || cp >= 0xe000 && cp <= 0xfffd || cp >= 0x10000 && cp <= 0x10ffff ? cp : 0xfffd));
        xml.writeStartElement(name);
        xml.writeCharacters(legal.toString());
        xml.writeEndElement();
    }
}
