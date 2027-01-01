package vit;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

@SpringBootTest
@AutoConfigureMockMvc
class OrderingTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    private final MockHttpSession customer = new MockHttpSession();
    private final String cart = """
        {"canteen":"mayuri","who":"Private student","lines":[{"id":"m1","q":2}],"expectedTotal":240}
        """;

    private MockHttpServletRequestBuilder send(String path, String body) {
        return post("/api/"+path).with(csrf()).contentType("application/json").content(body);
    }
    private MockHttpServletRequestBuilder vendor(String path, String body) {
        return send("vendor/"+path,body).with(user("vendor").roles("VENDOR"));
    }

    @Test void orderLifecycle() throws Exception {
        mvc.perform(get("/vendor").accept("text/html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/vendor/state")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/csrf").session(customer)).andExpect(jsonPath("$.token").isNotEmpty());
        mvc.perform(post("/api/orders").contentType("application/json").content(cart)).andExpect(status().isForbidden());
        mvc.perform(send("orders",cart.replace("240","1"))).andExpect(status().isConflict());
        String json = mvc.perform(send("orders",cart).session(customer))
            .andExpect(status().isOk()).andExpect(jsonPath("$.state").value("PLACED"))
            .andExpect(jsonPath("$.total").value(240)).andReturn().getResponse().getContentAsString();
        String id = mapper.readTree(json).get("id").asText();
        String path = "orders/"+id;
        mvc.perform(get("/api/state")).andExpect(content().string(not(containsString("Private student"))))
            .andExpect(content().string(not(containsString(id))));
        mvc.perform(get("/api/state").session(customer)).andExpect(content().string(containsString(id)));
        mvc.perform(send("vendor/"+path,"{}")).andExpect(status().isUnauthorized());
        mvc.perform(vendor(path,"{\"state\":\"READY\"}")).andExpect(status().isConflict());
        for (var state : new String[]{"ACCEPTED","READY","DELIVERED"})
            mvc.perform(vendor(path,"{\"state\":\""+state+"\"}")).andExpect(status().isOk());
        mvc.perform(send(path+"/rating","{\"rating\":5}")).andExpect(status().isForbidden());
        mvc.perform(send(path+"/rating","{\"rating\":5}").session(customer)).andExpect(status().isOk());
    }

    @Test void enforceStockAndPause() throws Exception {
        String bistro = cart.replace("mayuri","bistro").replace("m1","b1");
        String path = "stalls/bistro";
        mvc.perform(vendor(path,"{\"key\":\"b1\",\"enabled\":false}")).andExpect(status().isOk());
        mvc.perform(send("orders",bistro)).andExpect(status().isConflict());
        mvc.perform(vendor(path,"{\"key\":\"b1\",\"enabled\":true}")).andExpect(status().isOk());
        mvc.perform(vendor(path,"{\"key\":\"paused\",\"enabled\":true}")).andExpect(status().isOk());
        mvc.perform(send("orders",bistro)).andExpect(status().isConflict());
        mvc.perform(vendor(path,"{\"key\":\"paused\",\"enabled\":false}")).andExpect(status().isOk());
        mvc.perform(vendor(path,"{\"key\":\"autoAccept\",\"enabled\":true}")).andExpect(status().isOk());
        mvc.perform(send("orders",bistro)).andExpect(jsonPath("$.state").value("ACCEPTED"));
    }
}
