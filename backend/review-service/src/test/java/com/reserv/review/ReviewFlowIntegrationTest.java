package com.reserv.review;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reserv.review.event.BookingCompletedEvent;
import com.reserv.review.event.BookingEventListener;
import com.reserv.review.event.RatingUpdatedEvent;
import com.reserv.review.repository.ProviderRatingSummaryRepository;
import com.reserv.review.repository.ReviewRepository;
import com.reserv.review.repository.ReviewableBookingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Parcours complet booking.completed -> avis REST -> review.rating-updated, avec une vraie base (H2)
 * et de vraies transactions. Seul l'envoi vers RabbitMQ est simulé.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReviewFlowIntegrationTest {

    private static final long PROVIDER_ID = 15L;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private MessageConverter messageConverter;
    @Autowired
    private BookingEventListener listener;
    @Autowired
    private ReviewRepository reviewRepository;
    @Autowired
    private ReviewableBookingRepository reviewableBookingRepository;
    @Autowired
    private ProviderRatingSummaryRepository summaryRepository;

    @MockBean
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void cleanDatabase() {
        reviewRepository.deleteAll();
        reviewableBookingRepository.deleteAll();
        summaryRepository.deleteAll();
    }

    @Test
    @DisplayName("booking.completed autorise l'avis sans le créer ; un doublon est ignoré")
    void bookingCompleted_makesBookingReviewable() throws Exception {
        createReview(42, 7, 5).andExpect(status().isForbidden());

        receiveBookingCompleted(42, 7);
        receiveBookingCompleted(42, 7);

        assertEquals(1, reviewableBookingRepository.count());
        assertEquals(0, reviewRepository.count());
        mockMvc.perform(get("/api/reviews/booking/42/eligibility").header("X-User-Id", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligible").value(true));
        verify(rabbitTemplate, never()).convertAndSend(any(String.class), any(String.class), any(Object.class));
    }

    @Test
    @DisplayName("Un avis est créé puis consulté via REST ; un second avis est refusé (409)")
    void createAndReadReview() throws Exception {
        receiveBookingCompleted(42, 7);

        long id = createdId(createReview(42, 7, 5));

        mockMvc.perform(get("/api/reviews/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(42))
                .andExpect(jsonPath("$.rating").value(5));
        mockMvc.perform(get("/api/reviews/provider/" + PROVIDER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        assertTrue(reviewableBookingRepository.findById(42L).orElseThrow().getReviewed());

        createReview(42, 7, 4).andExpect(status().isConflict());
        assertPublishedAverages("5.00");
    }

    @Test
    @DisplayName("La moyenne est correcte et publiée seulement quand elle change")
    void ratingUpdated_publishedOnlyWhenAverageChanges() throws Exception {
        for (int booking = 1; booking <= 4; booking++) {
            receiveBookingCompleted(booking, 7);
        }

        createReview(1, 7, 5).andExpect(status().isCreated());                 // 5.00
        createReview(2, 7, 5).andExpect(status().isCreated());                 // 5.00, inchangée
        long third = createdId(createReview(3, 7, 4));                         // 14/3 = 4.67
        updateReview(third, 4).andExpect(status().isOk());                     // 4.67, inchangée
        updateReview(third, 2).andExpect(status().isOk());                     // 12/3 = 4.00
        mockMvc.perform(delete("/api/reviews/" + third).header("X-User-Id", 7))
                .andExpect(status().isNoContent());                            // 5.00

        assertPublishedAverages("5.00", "4.67", "4.00", "5.00");
        mockMvc.perform(get("/api/reviews/provider/" + PROVIDER_ID + "/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(5.0))
                .andExpect(jsonPath("$.ratingCount").value(2));
    }

    @Test
    @DisplayName("Si RabbitMQ est indisponible, l'avis est quand même enregistré (201)")
    void rabbitDown_reviewStillCreated() throws Exception {
        doThrow(new AmqpConnectException(new java.net.ConnectException("refused")))
                .when(rabbitTemplate).convertAndSend(any(String.class), any(String.class), any(Object.class));
        receiveBookingCompleted(42, 7);

        createReview(42, 7, 5).andExpect(status().isCreated());

        assertEquals(1, reviewRepository.count());
    }

    @Test
    @DisplayName("Le JSON publié respecte l'enveloppe {eventId, eventType, data}")
    void ratingUpdated_jsonFormat() throws Exception {
        receiveBookingCompleted(42, 7);
        createReview(42, 7, 5).andExpect(status().isCreated());

        Message message = messageConverter.toMessage(publishedEvents(1).get(0), new MessageProperties());
        JsonNode json = objectMapper.readTree(message.getBody());

        assertFalse(json.get("eventId").asText().isBlank());
        assertEquals("ReviewRatingUpdated", json.get("eventType").asText());
        assertEquals(PROVIDER_ID, json.get("data").get("providerId").asLong());
        assertEquals(5.0, json.get("data").get("averageRating").asDouble());
        assertEquals(1, json.get("data").get("ratingCount").asInt());
    }

    // ------------------------------------------------------------------ helpers

    /** Passe par le vrai convertisseur JSON, avec les champs préparés par le Booking Service. */
    private void receiveBookingCompleted(long bookingId, long clientId) {
        String json = """
                {"eventId":"evt-%d","eventType":"BookingCompleted",
                 "data":{"bookingId":%d,"clientId":%d,"providerId":%d,"serviceId":3,"status":"COMPLETED"}}
                """.formatted(bookingId, bookingId, clientId, PROVIDER_ID);
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setInferredArgumentType(BookingCompletedEvent.class);
        Message message = MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                .andProperties(properties).build();
        listener.onBookingCompleted((BookingCompletedEvent) messageConverter.fromMessage(message));
    }

    private ResultActions createReview(long bookingId, long clientId, int rating) throws Exception {
        return mockMvc.perform(post("/api/reviews")
                .header("X-User-Id", clientId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookingId\":%d,\"providerId\":%d,\"rating\":%d,\"comment\":\"Bien\"}"
                        .formatted(bookingId, PROVIDER_ID, rating)));
    }

    private ResultActions updateReview(long id, int rating) throws Exception {
        return mockMvc.perform(put("/api/reviews/" + id)
                .header("X-User-Id", 7)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":%d}".formatted(rating)));
    }

    private long createdId(ResultActions result) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private List<RatingUpdatedEvent> publishedEvents(int expected) {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, times(expected))
                .convertAndSend(eq("awd.events"), eq("review.rating-updated"), captor.capture());
        return captor.getAllValues().stream().map(RatingUpdatedEvent.class::cast).toList();
    }

    private void assertPublishedAverages(String... averages) {
        assertEquals(List.of(averages), publishedEvents(averages.length).stream()
                .map(event -> event.getData().getAverageRating().toPlainString()).toList());
    }
}
