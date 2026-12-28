package com.stockline.security;

import com.stockline.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SecurityTest extends IntegrationTest {

    @Test
    void loginGivesATokenThatIdentifiesTheUser() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\" Seller@Test.io \",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("SELLER"));

        get(seller, "/api/auth/me")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locationId").value(store.getId()));
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        for (String email : new String[]{"seller@test.io", "nobody@test.io"}) {
            mvc.perform(MockMvcRequestBuilders.post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"password\":\"wrong\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
        }
    }

    @Test
    void anonymousAndForgedTokensAreRefused() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/products")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(MockMvcRequestBuilders.get("/api/products").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disabledAccountLosesAccessEvenWithAValidToken() throws Exception {
        String token = auth.login(seller.email(), PASSWORD).token();
        patch(admin, "/api/users/" + seller.id(), "{\"active\":false}").andExpect(status().isOk());

        mvc.perform(MockMvcRequestBuilders.get("/api/products").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void onlyAdminManagesAccounts() throws Exception {
        String body = """
                {"email":"new@test.io","password":"password123","role":"SELLER","locationId":%d}
                """.formatted(store.getId());
        post(manager, "/api/users", body).andExpect(status().isForbidden());
        post(admin, "/api/users", body).andExpect(status().isCreated());
        post(admin, "/api/users", body).andExpect(status().isConflict());
        post(admin, "/api/users", "{\"email\":\"x@test.io\",\"password\":\"password123\",\"role\":\"SELLER\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("LOCATION_REQUIRED"));
    }

    @Test
    void adminCannotLockThemselvesOut() throws Exception {
        patch(admin, "/api/users/" + admin.id(), "{\"active\":false}")
                .andExpect(status().isUnprocessableContent());
    }
}
