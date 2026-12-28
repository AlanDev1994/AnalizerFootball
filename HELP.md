# Getting Started

### Telegram match alerts

Configure `TELEGRAM_BOT_TOKEN` and `TELEGRAM_ALERT_CHAT_ID` in `.env`, along with
`API_FOOTBALL_API_KEY`. Start a conversation with the bot using `/start` so Telegram
allows it to send messages. The monitor checks only live fixtures matching records
in `MatchGame` whose `dataMatchGame` is today's date. It checks every 60 seconds by
default; change `FOOTBALL_ALERT_POLLING_DELAY_MS` to adjust the interval.

Alerts use different labels for sustained superiority, extreme superiority, and
back-and-forth shots. Sustained superiority requires a possession lead of at least
10 percentage points and two more shots for five minutes. Extreme superiority uses
20 percentage points, five more shots, and three more shots on target. The follow-up
checks the same superiority five minutes after its initial alert. A back-and-forth
alert is sent when each team records at least two additional shots in the same
five-minute window.

### Automatic daily match registration

The application registers a `MatchSelection` and that day's matches every day at
midnight, using the `America/Sao_Paulo` timezone by default. It includes the
Bundesliga and 2. Bundesliga, Primeira Liga, La Liga and La Liga 2, Serie A
(Italy), Premier League, Ligue 1, and Brasileirão Série A and B. Registration
logs each selection and match created. Set `MATCH_GAME_TIMEZONE` to change the
timezone and `MATCH_GAME_REGISTRATION_CRON` to change the schedule.

### Reference Documentation
For further reference, please consider the following sections:

* [Official Apache Maven documentation](https://maven.apache.org/guides/index.html)
* [Spring Boot Maven Plugin Reference Guide](https://docs.spring.io/spring-boot/4.2.1/maven-plugin)
* [Create an OCI image](https://docs.spring.io/spring-boot/4.2.1/maven-plugin/build-image.html)
* [Spring Web](https://docs.spring.io/spring-boot/4.2.1/reference/web/servlet.html)
* [SpringDoc OpenAPI](https://springdoc.org/)

### Guides
The following guides illustrate how to use some features concretely:

* [Building a RESTful Web Service](https://spring.io/guides/gs/rest-service/)
* [Serving Web Content with Spring MVC](https://spring.io/guides/gs/serving-web-content/)
* [Building REST services with Spring](https://spring.io/guides/tutorials/rest/)
* [SpringDoc OpenAPI](https://github.com/springdoc/springdoc-openapi-demos/)
* [Accessing data with MySQL](https://spring.io/guides/gs/accessing-data-mysql/)

### Maven Parent overrides

Due to Maven's design, elements are inherited from the parent POM to the project POM.
While most of the inheritance is fine, it also inherits unwanted elements like `<license>` and `<developers>` from the parent.
To prevent this, the project POM contains empty overrides for these elements.
If you manually switch to a different parent and actually want the inheritance, you need to remove those overrides.
