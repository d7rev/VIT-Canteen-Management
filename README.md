# VIT Canteen | Spring Boot

Students at VIT Bhopal can pre-order from Mayuri, Bistro and AB Dakshin, choose a pickup slot and follow their token. Kitchen staff manage stock, pause orders and move tickets from the incoming queue to pickup.

**Java 21 · Spring Boot · PostgreSQL · Spring Data JPA · Spring Security · WebSockets**

## Live application

[Customer portal](https://vit-canteen-d7rev.onrender.com/) · [Vendor sign-in](https://vit-canteen-d7rev.onrender.com/vendor)

The service may take a minute to start after inactivity. Orders are saved in PostgreSQL. Please avoid placing test orders on the live site.

## Run locally

Start with an empty PostgreSQL database owned by the application user. Use JDK 21, Maven 3.9+ and Node 22+ for the frontend checks. Set the following environment variables in your shell or IDE. Keep credentials out of source control.

| Variable | Value |
| --- | --- |
| JDBC_DATABASE_URL | Defaults to jdbc:postgresql://localhost:5432/canteen |
| DB_USER | Defaults to canteen |
| DB_PASSWORD | Database password |
| VENDOR_PASSWORD | Strong, unique password for the vendor login |
| PORT | Defaults to 8080 |

Run **mvn spring-boot:run**. Flyway creates the tables and three stalls on startup. The shared [catalogue](src/main/resources/menu.json) supplies the initial availability of 42 items. Each new database starts with an empty queue.

- [Customer ordering](http://localhost:8080/) uses a browser session. Keep the same session to follow and rate an order.
- [Vendor dashboard](http://localhost:8080/vendor) requires username **vendor** and VENDOR_PASSWORD. Use a separate browser profile to test both roles.

## Order flow

1. The server checks item IDs, quantities, prices, pickup time, stall availability and stock. A PostgreSQL row lock serializes token allocation per stall.
2. Staff can accept or reject a placed order. Accepted orders move to ready and then delivered. Only the ordering session can rate a delivered order.
3. After a transaction commits, a WebSocket message tells both portals to refresh. Clients reconnect after interruption and refresh every 30 seconds as a fallback.

Customers see shared queue activity without other customers’ names, IDs, tokens or feedback. Payment is at the counter. One vendor login currently manages all three stalls. Sessions and notifications are local to one application instance. A restart ends active sessions but preserves PostgreSQL records.

## Verify

Run **node scripts/check.mjs** for browser syntax and menu checks. Run **mvn clean verify** only with a dedicated test database. Tests create orders and modify stock. [GitHub Actions](.github/workflows/verify.yml) provisions a temporary PostgreSQL 16 database and runs both portals in Chrome.

## Deploy

Create a dedicated Neon PostgreSQL database and use the JDBC connection string with SSL required. Put the username and password in separate environment variables. Use the [Render blueprint](render.yaml) with the Docker runtime. Render generates VENDOR_PASSWORD. Retrieve it privately from the service environment. Use HTTPS and a single instance. Check **/api/menu**, **/** and **/vendor** after deployment.

The application does not import historical orders or connect to the previous datastore. Deploying a new instance does not shut down older sites.
