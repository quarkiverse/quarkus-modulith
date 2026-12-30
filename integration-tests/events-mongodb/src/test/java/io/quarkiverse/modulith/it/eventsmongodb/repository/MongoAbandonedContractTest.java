package io.quarkiverse.modulith.it.eventsmongodb.repository;

import java.util.Optional;
import java.util.UUID;

import org.bson.BsonBinary;
import org.bson.BsonDateTime;
import org.bson.BsonDocument;
import org.bson.BsonString;
import org.bson.UuidRepresentation;

import com.mongodb.client.MongoDatabase;

import io.quarkiverse.modulith.events.config.EventsConfig.CompletionMode;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.mongodb.runtime.MongoDbEventPublicationRepository;
import io.quarkiverse.modulith.events.mongodb.runtime.MongoStore;
import io.quarkiverse.modulith.events.mongodb.runtime.NoMongoSessions;
import io.quarkiverse.modulith.events.tck.AbandonedPublicationsContract;
import io.quarkiverse.modulith.events.tck.TckEvent;

class MongoAbandonedContractTest extends AbandonedPublicationsContract {

    private final MongoDatabase database = Mongo.emptyDatabase("abandoned");
    private final EventPublicationRepository repository = new MongoDbEventPublicationRepository(new MongoStore(
            database, new TckEventSerializer(), new NoMongoSessions(), CompletionMode.UPDATE,
            UuidRepresentation.STANDARD));

    @Override
    protected EventPublicationRepository repository() {
        return repository;
    }

    @Override
    protected Optional<UUID> insertWithoutStatus(String eventId) {
        UUID id = UUID.randomUUID();
        database.getCollection("event_publication", BsonDocument.class)
                .insertOne(new BsonDocument("_id", new BsonBinary(id, UuidRepresentation.STANDARD))
                        .append("publicationDate", new BsonDateTime(T0.toEpochMilli()))
                        .append("listenerId", new BsonString(LISTENER.value()))
                        .append("event", new BsonDocument("_class", new BsonString(TckEvent.class.getName()))
                                .append("id", new BsonString(eventId))));
        return Optional.of(id);
    }
}
