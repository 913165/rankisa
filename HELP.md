# Getting Started

### Reference Documentation

For further reference, please consider the following sections:

* [Official Apache Maven documentation](https://maven.apache.org/guides/index.html)
* [Spring Boot Maven Plugin Reference Guide](https://docs.spring.io/spring-boot/4.2.0/maven-plugin)
* [Create an OCI image](https://docs.spring.io/spring-boot/4.2.0/maven-plugin/build-image.html)
* [Thymeleaf](https://docs.spring.io/spring-boot/4.2.0/reference/web/servlet.html#web.servlet.spring-mvc.template-engines)
* [Spring Web](https://docs.spring.io/spring-boot/4.2.0/reference/web/servlet.html)

### Guides

The following guides illustrate how to use some features concretely:

* [Handling Form Submission](https://spring.io/guides/gs/handling-form-submission/)
* [Building a RESTful Web Service](https://spring.io/guides/gs/rest-service/)
* [Serving Web Content with Spring MVC](https://spring.io/guides/gs/serving-web-content/)
* [Building REST services with Spring](https://spring.io/guides/tutorials/rest/)

### RANKISA account setup

Learners can create an account at `/register` and sign in at `/login` using their personal email address and password; learner email addresses are not restricted to the `rankisa.in` domain. Accounts and BCrypt password hashes are stored in PostgreSQL.

The administrator account is provisioned from environment variables at application startup. Administrator emails must use the `@rankisa.in` domain. Configure both `RANKISA_ADMIN_EMAIL` and `RANKISA_ADMIN_PASSWORD` before starting the application. The configured password is also synchronized to an existing administrator account on startup if it differs; this does not change the account's role. The administrator password must contain at least 7 characters and no more than 72 UTF-8 bytes. For example, in PowerShell:

```powershell
$env:RANKISA_ADMIN_EMAIL = "sam@rankisa.in"
$env:RANKISA_ADMIN_PASSWORD = "replace-with-a-unique-strong-password"
.\mvnw.cmd spring-boot:run
```

Administrators sign in at `/login` and are redirected to the admin console. Learner accounts cannot access admin routes.

For local testing, an optional learner account can be provisioned by setting `RANKISA_TEST_USER_EMAIL` and `RANKISA_TEST_USER_PASSWORD`. Both values must be supplied; the account is created with the learner role, and an existing learner password is synchronized at startup. Set `RANKISA_TEST_USER_PREVIOUS_EMAIL` to an old address to migrate that configured test learner to a new address; the old account is removed only if the destination address does not already exist and the old account is a learner. This provisioning cannot change an administrator account's role.

The admin account list includes a saved `Internal`/`External` account type. New `@rankisa.in` registrations are classified as internal; other learner addresses are external by default. Administrators can adjust the type for any listed account and save all row changes together.

Administrators can generate an exam for an internal learner from the account list. Choose the percentage of answers to pre-fill correctly (10%–90%); the learner sees the 60-question, 90-minute exam on their dashboard with that many answers selected. The learner can review and change any answer, then manually submit the exam to see the normal final score and pass/fail result. Generating another exam replaces the learner's current one.

Signed-in learners can start a free mock test from any certification card on the dashboard. Mock test scores do not use official exam attempts, unlock certification access, or grant certificates.

### Exam question bank

The CAP exam questions are maintained in `data/questions-cap.json`. CAA uses `data/questions-caa.json`, and CAIA uses `data/questions-caia.json`. Each entry has a unique `id`, `topic`, difficulty `level` (`EASY`, `INTERMEDIATE`, or `ADVANCED`), `prompt`, four `options`, and a `correctAnswer` whose text must exactly match one option. The app validates the question count, difficulty distribution (20/25/15), and answer/options when it starts; invalid or missing question-bank data prevents startup rather than silently serving an incomplete exam.

Edit the JSON file to update questions, then restart the app. Questions and options are shuffled for each exam. The answer key is used only by the server to grade submissions and is not included in the exam page.

### Maven Parent overrides

Due to Maven's design, elements are inherited from the parent POM to the project POM.
While most of the inheritance is fine, it also inherits unwanted elements like `<license>` and `<developers>` from the
parent.
To prevent this, the project POM contains empty overrides for these elements.
If you manually switch to a different parent and actually want the inheritance, you need to remove those overrides.
