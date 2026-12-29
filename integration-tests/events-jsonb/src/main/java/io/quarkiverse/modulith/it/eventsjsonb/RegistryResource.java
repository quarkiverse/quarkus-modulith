package io.quarkiverse.modulith.it.eventsjsonb;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.Year;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import jakarta.inject.Inject;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;

import io.agroal.api.AgroalDataSource;
import io.quarkiverse.modulith.events.IncompleteEventPublications;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.EventSerializer;
import io.quarkiverse.modulith.events.core.PublicationTargetIdentifier;
import io.quarkiverse.modulith.events.core.TargetEventPublication;
import io.quarkiverse.modulith.it.eventsjsonb.fulfillment.Deliveries;
import io.quarkiverse.modulith.it.eventsjsonb.fulfillment.FulfillmentListeners;
import io.quarkiverse.modulith.it.eventsjsonb.orders.Orders;
import io.quarkiverse.modulith.moments.DayHasPassed;
import io.quarkiverse.modulith.moments.HourHasPassed;
import io.quarkiverse.modulith.moments.MinuteHasPassed;
import io.quarkiverse.modulith.moments.MonthHasPassed;
import io.quarkiverse.modulith.moments.Quarter;
import io.quarkiverse.modulith.moments.QuarterHasPassed;
import io.quarkiverse.modulith.moments.SecondHasPassed;
import io.quarkiverse.modulith.moments.ShiftedQuarter;
import io.quarkiverse.modulith.moments.WeekHasPassed;
import io.quarkiverse.modulith.moments.YearHasPassed;

/**
 * Drives the registry over HTTP, so the same tests run against the packaged and the native application.
 */
@Path("/")
public class RegistryResource {

    private static final String JACKSON_MAPPER = "tools.jackson.databind.json.JsonMapper";

    @Inject
    Orders orders;

    @Inject
    Deliveries deliveries;

    @Inject
    IncompleteEventPublications incomplete;

    @Inject
    EventPublicationRepository repository;

    @Inject
    EventSerializer serializer;

    @Inject
    AgroalDataSource dataSource;

    @POST
    @Path("/orders/{id}")
    public void place(@PathParam("id") String id) {
        orders.place(id);
    }

    @POST
    @Path("/orders/{id}/payment")
    public void pay(@PathParam("id") String id) {
        orders.pay(id);
    }

    @POST
    @Path("/orders/{id}/dispatch")
    public void dispatch(@PathParam("id") String id) {
        orders.dispatch(id);
    }

    @POST
    @Path("/orders/{id}/delivery")
    public void deliver(@PathParam("id") String id) {
        orders.deliver(id);
    }

    @POST
    @Path("/failures/{deliveries}")
    public void failNext(@PathParam("deliveries") int count) {
        deliveries.failNext(count);
    }

    @GET
    @Path("/received")
    public List<String> received() {
        return deliveries.received();
    }

    /**
     * Reads the rows with SQL, so the tests see the stored JSON and rows whose event cannot be read.
     */
    @GET
    @Path("/publications")
    public List<PublicationView> publications() throws SQLException {
        List<PublicationView> views = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT listener_id, event_type, status,"
                        + " completion_attempts, serialized_event FROM event_publication ORDER BY publication_date");
                ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                views.add(new PublicationView(rows.getString(1), rows.getString(2), rows.getString(3), rows.getInt(4),
                        rows.getString(5)));
            }
        }
        return views;
    }

    /**
     * Reads the incomplete publications back from the store and hands them to their listeners.
     */
    @POST
    @Path("/publications/resubmission")
    public int resubmit() {
        return incomplete.resubmitIncompletePublications(publication -> true);
    }

    /**
     * Stores a publication of a type no listener takes for an existing listener, as somebody with write access to the
     * table could.
     */
    @POST
    @Path("/publications/intruder")
    public void storeIntruder() {
        Intruder intruder = new Intruder();
        intruder.setPayload("anything");
        Intruder.BOUND.set(0);
        repository.create(TargetEventPublication.of(intruder,
                PublicationTargetIdentifier.of(FulfillmentListeners.ON_ORDER_PLACED), Instant.now()));
    }

    @GET
    @Path("/publications/intruder/bound")
    public int intruderBound() {
        return Intruder.BOUND.get();
    }

    @DELETE
    @Path("/publications")
    public void clear() {
        repository.deleteCompletedPublications();
        repository.deletePublications(repository.findIncompletePublications().stream()
                .map(TargetEventPublication::getIdentifier).toList());
        deliveries.clear();
    }

    @GET
    @Path("/serializer")
    public SerializerView serializer() {
        return new SerializerView(serializer.getClass().getName(), isPresent(JACKSON_MAPPER));
    }

    /**
     * Writes every moment type with the event serializer and reads it back.
     */
    @GET
    @Path("/moments")
    public List<MomentView> moments() {
        return Stream.of(SecondHasPassed.of(LocalDateTime.of(2026, 11, 16, 13, 0, 5)),
                MinuteHasPassed.of(LocalDateTime.of(2026, 11, 16, 13, 5)),
                HourHasPassed.of(LocalDateTime.of(2026, 11, 16, 13, 0)), DayHasPassed.of(LocalDate.of(2026, 11, 16)),
                WeekHasPassed.of(Year.of(2026), 46, Locale.US), MonthHasPassed.of(YearMonth.of(2026, 2)),
                QuarterHasPassed.of(Year.of(2026), ShiftedQuarter.of(Quarter.Q3, Month.FEBRUARY)), YearHasPassed.of(2026),
                ShiftedQuarter.of(Quarter.Q4, Month.APRIL))
                .map(this::roundTrip)
                .toList();
    }

    private MomentView roundTrip(Object moment) {
        Object json = serializer.serialize(moment);
        return new MomentView(moment.getClass().getSimpleName(), json.toString(),
                moment.equals(serializer.deserialize(json, moment.getClass())));
    }

    private static boolean isPresent(String className) {
        try {
            Class.forName(className, false, Thread.currentThread().getContextClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
