package vit;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.view.RedirectView;

@SpringBootApplication
@RestController
public class Canteen {
    public static void main(String[] args) {
        SpringApplication.run(Canteen.class, args);
    }

    public record Item(String id, String c, String name, int price, int prep,
                       boolean stock, String cat, String diet) {}
    public record Line(String id, int q) {}
    public record Cart(String canteen, List<Line> lines) {}
    public record Quote(long total) {}

    private final Map<String, Item> items = new LinkedHashMap<>();

    public Canteen(ObjectMapper mapper) throws IOException {
        try (var stream = new ClassPathResource("menu.json").getInputStream()) {
            for (Item item : mapper.readValue(stream, Item[].class)) {
                if (items.put(item.id(), item) != null)
                    throw new IOException("Duplicate menu ID " + item.id());
            }
        }
    }

    @GetMapping({"/", "/customer", "/customer/"})
    public RedirectView customer() {
        return new RedirectView("/customer/canteen-customer-site.html", true);
    }

    @GetMapping({"/vendor", "/vendor/"})
    public RedirectView vendor() {
        return new RedirectView("/vendor/canteen-vendor-app.html", true);
    }

    @GetMapping("/api/menu")
    public Collection<Item> menu() {
        return items.values();
    }

    @PostMapping("/api/quote")
    public Quote quote(@RequestBody Cart cart) {
        if (cart.lines() == null || cart.lines().isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Empty cart");
        Set<String> seen = new HashSet<>();
        long total = 0;
        for (Line line : cart.lines()) {
            Item item = line == null ? null : items.get(line.id());
            if (item == null || !item.c().equals(cart.canteen()) ||
                    line.q() <= 0 || line.q() > 99 || !seen.add(line.id()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid cart line");
            total += (long) item.price() * line.q();
        }
        return new Quote(total);
    }
}
