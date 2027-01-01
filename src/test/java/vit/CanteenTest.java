package vit;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CanteenTest {
    @Autowired MockMvc mvc;

    @Test void servesBothAppsAndMenu() throws Exception {
        for (String path : new String[]{"/customer/canteen-customer-site.html",
                                        "/vendor/canteen-vendor-app.html"})
            mvc.perform(get(path).with(user("vendor").roles("VENDOR"))).andExpect(status().isOk());
        mvc.perform(get("/api/menu")).andExpect(jsonPath("$.length()").value(42));
    }

    @Test void quotesCartAndRejectsInvalidLines() throws Exception {
        String cart = """
            {"canteen":"mayuri","lines":[{"id":"m1","q":2},{"id":"m3","q":1}]}
            """;
        mvc.perform(post("/api/quote").with(csrf()).contentType("application/json").content(cart))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(350));
        for (String invalid : new String[]{cart.replace("m3","b1"), cart.replace("m3","m1"),
                cart.replace("m3","unknown"), cart.replace(":2",":0"), "{}"})
            mvc.perform(post("/api/quote").with(csrf()).contentType("application/json").content(invalid))
                .andExpect(status().isBadRequest());
    }
}
