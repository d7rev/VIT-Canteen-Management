# VIT Canteen | VIT Bhopal

Order from Mayuri, Bistro or Dakshin, then follow the token from the kitchen queue to pickup. A separate vendor dashboard handles incoming orders, stock changes and daily sales.

**Spring Boot 3 · Java · Firebase Cloud Firestore · JavaScript · Progressive Web Apps**

## Live demos on Netlify

[Customer ordering](https://customer-001.netlify.app/) · [Vendor dashboard](https://vendor-001.netlify.app/)

These sites run the earlier Firebase version. Please browse only. Demo controls can change shared order data. To try the Spring Boot version, follow the setup below.

## Run locally

Use JDK 21, Maven 3.9+ and an internet connection. Run these commands from the project root.

~~~sh
mvn clean verify
mvn spring-boot:run
~~~

| Portal | Local URL | Features |
| --- | --- | --- |
| Customer | http://localhost:8080/ | Search 42 items, schedule pickup, track queue position and rate completed orders |
| Vendor | http://localhost:8080/vendor | Accept or decline orders, update availability, mark food ready and record pickups |

**Before testing orders**, replace the Firebase web configuration in both HTML files with the same test project. The existing configuration connects to live data. Never paste service account credentials into browser code.

## How an order works

1. Spring serves both portals and loads the shared catalogue from [menu.json](src/main/resources/menu.json).
2. Checkout sends item IDs and quantities to Spring. The server checks the stall, rejects invalid or duplicate lines and computes the total in rupees.
3. A Firestore transaction increments the stall counter and writes the order. Both portals receive status changes through snapshot listeners.

| Endpoint | Request | Response |
| --- | --- | --- |
| GET /api/menu | No body | Catalogue with price, prep time and default availability |
| POST /api/quote | {"canteen":"mayuri","lines":[{"id":"m1","q":2}]} | {"total":240} |

## Development

- Run **node scripts/check.mjs** with Node 22+ to check menu data, icons, portal scripts and service workers.
- Run **mvn clean verify** to test HTTP routes and quote validation, then build the executable JAR.
- Deploy **java -jar target/canteen-1.0.0.jar** behind HTTPS. Static hosting alone cannot serve the Java endpoints.
- Keep Android signing material outside the repository. Distribute built packages through releases.

## Deployment limits

This is a campus prototype. Firestore holds live availability and order state. Clients can write directly, so pricing checks alone cannot enforce payment or vendor permissions. Before operating with real customers, require authenticated roles, restrict Firestore access and validate orders against live stock in a trusted backend. Counter payment is the default. UPI links are disabled until a payee is configured and do not verify payment.
