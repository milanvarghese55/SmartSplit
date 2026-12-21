package com.smartsplit.web;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SmartSplitIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/groups"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void swaggerUiIsPublic() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void endToEndLedgerFlow() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String aliceEmail = "alice-" + suffix + "@example.com";
        String bobEmail = "bob-" + suffix + "@example.com";
        String carolEmail = "carol-" + suffix + "@example.com";
        String outsiderEmail = "outsider-" + suffix + "@example.com";

        String aliceToken = register("Alice", aliceEmail);
        String bobToken = register("Bob", bobEmail);
        register("Carol", carolEmail);
        String outsiderToken = register("Outsider", outsiderEmail);

        MvcResult groupResult = mockMvc.perform(post("/api/groups")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Lisbon Trip","description":"Summer weekend","currency":"EUR"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.members", hasSize(1)))
                .andReturn();
        long groupId = ((Number) JsonPath.read(groupResult.getResponse().getContentAsString(), "$.id")).longValue();

        mockMvc.perform(post("/api/groups/" + groupId + "/members")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + bobEmail + "\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/groups/" + groupId + "/members")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + carolEmail + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members", hasSize(3)));

        mockMvc.perform(get("/api/groups/" + groupId)
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        MvcResult membersResult = mockMvc.perform(get("/api/groups/" + groupId + "/members")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andReturn();
        String membersJson = membersResult.getResponse().getContentAsString();
        long aliceId = memberId(membersJson, aliceEmail);
        long bobId = memberId(membersJson, bobEmail);
        long carolId = memberId(membersJson, carolEmail);

        MvcResult expenseResult = mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description":"Dinner, seafood",
                                  "amountCents":1000,
                                  "paidByUserId":%d,
                                  "splitType":"EQUAL",
                                  "expenseDate":"2026-06-15",
                                  "participantUserIds":[%d,%d,%d]
                                }
                                """.formatted(aliceId, aliceId, bobId, carolId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.splits", hasSize(3)))
                .andReturn();
        long expenseId = ((Number) JsonPath.read(expenseResult.getResponse().getContentAsString(), "$.id")).longValue();

        mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description":"Taxi",
                                  "amountCents":3000,
                                  "paidByUserId":%d,
                                  "splitType":"EXACT",
                                  "splits":[
                                    {"userId":%d,"amountCents":1000},
                                    {"userId":%d,"amountCents":1000},
                                    {"userId":%d,"amountCents":1000}
                                  ]
                                }
                                """.formatted(bobId, aliceId, bobId, carolId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description":"Museum",
                                  "amountCents":900,
                                  "paidByUserId":%d,
                                  "splitType":"PERCENTAGE",
                                  "splits":[
                                    {"userId":%d,"percentage":50.00},
                                    {"userId":%d,"percentage":25.00},
                                    {"userId":%d,"percentage":25.00}
                                  ]
                                }
                                """.formatted(aliceId, aliceId, bobId, carolId)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/groups/" + groupId + "/expenses/" + expenseId)
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Dinner, seafood"));

        mockMvc.perform(get("/api/groups/" + groupId + "/balances")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalNetCents").value(0))
                .andExpect(jsonPath("$.balances", hasSize(3)));

        MvcResult planResult = mockMvc.perform(get("/api/groups/" + groupId + "/settlements/plan")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transferCount").isNumber())
                .andReturn();
        String planJson = planResult.getResponse().getContentAsString();
        int transferCount = JsonPath.read(planJson, "$.transferCount");
        if (transferCount > 0) {
            long fromUserId = ((Number) JsonPath.read(planJson, "$.transfers[0].fromUserId")).longValue();
            long toUserId = ((Number) JsonPath.read(planJson, "$.transfers[0].toUserId")).longValue();
            long amountCents = ((Number) JsonPath.read(planJson, "$.transfers[0].amountCents")).longValue();
            mockMvc.perform(post("/api/groups/" + groupId + "/settlements")
                            .header("Authorization", "Bearer " + aliceToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"fromUserId":%d,"toUserId":%d,"amountCents":%d,"note":"Settled first transfer"}
                                    """.formatted(fromUserId, toUserId, amountCents)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.amountCents").value(amountCents));
        }

        mockMvc.perform(get("/api/groups/" + groupId + "/settlements")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/groups/" + groupId + "/expenses/export.csv")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("expenses.csv")))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(containsString("expense_id,expense_date,description")))
                .andExpect(content().string(containsString("\"Dinner, seafood\"")));

        mockMvc.perform(get("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/groups/" + groupId + "/expenses/" + expenseId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void rejectsInvalidExpensePayloads() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String token = register("Dana", "dana-" + suffix + "@example.com");
        MvcResult groupResult = mockMvc.perform(post("/api/groups")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Office lunch\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long groupId = ((Number) JsonPath.read(groupResult.getResponse().getContentAsString(), "$.id")).longValue();
        long userId = ((Number) JsonPath.read(groupResult.getResponse().getContentAsString(), "$.members[0].userId")).longValue();

        mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"Bad","amountCents":0,"paidByUserId":%d,"splitType":"EQUAL"}
                                """.formatted(userId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"dana-" + suffix + "@example.com\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    private String register(String name, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"password1","displayName":"%s"}
                                """.formatted(email, name)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isString())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private long memberId(String membersJson, String email) {
        java.util.List<Integer> ids = JsonPath.read(membersJson, "$[?(@.email=='" + email + "')].userId");
        return ids.get(0).longValue();
    }
}
