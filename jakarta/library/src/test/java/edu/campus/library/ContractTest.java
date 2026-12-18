package edu.campus.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

class ContractTest {

    static final String BASE = System.getProperty("api.base", "http://localhost:8080");
    static final String LIB_PASS = System.getProperty("librarian.pass", "");
    static final String STU_PASS = System.getProperty("student.pass", "");
    static final HttpClient HTTP = HttpClient.newHttpClient();

    static HttpResponse<String> call(String method, String path, String body) throws Exception {
        return callAs("librarian", LIB_PASS, method, path, body);
    }

    static String basic(String user, String pass) {
        return "Basic " + Base64.getEncoder()
                .encodeToString((user + ":" + pass).getBytes(StandardCharsets.UTF_8));
    }

    static HttpResponse<String> callAs(String user, String pass, String method,
                                       String path, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(BASE + path))
                .header("Content-Type", "application/json");
        if (user != null) b.header("Authorization", basic(user, pass));
        b.method(method, body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body));
        return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    static String bookJson() {
        return "{\"title\":\"T\",\"author\":\"A\",\"isbn\":\"" + isbn() + "\"}";
    }

    static String isbn() {
        return String.valueOf(ThreadLocalRandom.current()
                .nextLong(1_000_000_000_000L, 10_000_000_000_000L));
    }

    static long idFromLocation(HttpResponse<String> r) {
        String loc = r.headers().firstValue("Location").orElseThrow();
        return Long.parseLong(loc.substring(loc.lastIndexOf('/') + 1));
    }

    static long idFromBody(HttpResponse<String> r) {
        Matcher m = Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(r.body());
        assertTrue(m.find(), "no id in body: " + r.body());
        return Long.parseLong(m.group(1));
    }

    static long newBook() throws Exception {
        var r = call("POST", "/api/books",
                "{\"title\":\"T\",\"author\":\"A\",\"isbn\":\"" + isbn() + "\"}");
        assertEquals(201, r.statusCode());
        return idFromLocation(r);
    }

    static long newMember() throws Exception {
        return newMember("t" + System.nanoTime() + "@campus.edu");
    }

    static long newMember(String email) throws Exception {
        var r = call("POST", "/api/members",
                "{\"name\":\"Test\",\"email\":\"" + email + "\"}");
        assertEquals(201, r.statusCode());
        return idFromLocation(r);
    }

    static HttpResponse<String> borrow(long bookId, long memberId) throws Exception {
        return call("POST", "/api/loans",
                "{\"bookId\":" + bookId + ",\"memberId\":" + memberId + "}");
    }

    @Test
    void createValidBook() throws Exception {
        var r = call("POST", "/api/books",
                "{\"title\":\"T\",\"author\":\"A\",\"isbn\":\"" + isbn() + "\"}");
        assertEquals(201, r.statusCode());
        assertTrue(r.headers().firstValue("Location").isPresent());
    }

    @Test
    void blankTitleIs400() throws Exception {
        var r = call("POST", "/api/books",
                "{\"title\":\"\",\"author\":\"x\",\"isbn\":\"" + isbn() + "\"}");
        assertEquals(400, r.statusCode());
    }

    @Test
    void unknownBookIs404() throws Exception {
        assertEquals(404, call("GET", "/api/books/999999", null).statusCode());
    }

    @Test
    void listBooksIs200() throws Exception {
        assertEquals(200, callAs(null, null, "GET", "/api/books", null).statusCode());
    }

    @Test
    void updateBookIs200() throws Exception {
        long id = newBook();
        var r = call("PUT", "/api/books/" + id,
                "{\"title\":\"New\",\"author\":\"A\",\"isbn\":\"" + isbn() + "\"}");
        assertEquals(200, r.statusCode());
    }

    @Test
    void updateUnknownBookIs404() throws Exception {
        var r = call("PUT", "/api/books/999999",
                "{\"title\":\"New\",\"author\":\"A\",\"isbn\":\"" + isbn() + "\"}");
        assertEquals(404, r.statusCode());
    }

    @Test
    void deleteBookIs204() throws Exception {
        long id = newBook();
        assertEquals(204, call("DELETE", "/api/books/" + id, null).statusCode());
    }

    @Test
    void borrowAvailableBookIs201() throws Exception {
        assertEquals(201, borrow(newBook(), newMember()).statusCode());
    }

    @Test
    void borrowTwiceIs409() throws Exception {
        long book = newBook();
        assertEquals(201, borrow(book, newMember()).statusCode());
        assertEquals(409, borrow(book, newMember()).statusCode());
    }

    @Test
    void fourthLoanForMemberIs409() throws Exception {
        long member = newMember();
        for (int i = 0; i < 3; i++) {
            assertEquals(201, borrow(newBook(), member).statusCode());
        }
        assertEquals(409, borrow(newBook(), member).statusCode());
    }

    @Test
    void returnLoanIs200() throws Exception {
        var loan = borrow(newBook(), newMember());
        assertEquals(201, loan.statusCode());
        long id = idFromBody(loan);
        assertEquals(200, call("POST", "/api/loans/" + id + "/return", null).statusCode());
    }

    @Test
    void tenParallelLoansOneWinner() throws Exception {
        long book = newBook();
        List<Long> members = new ArrayList<>();
        for (int i = 0; i < 10; i++) members.add(newMember());

        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (long m : members) {
            results.add(pool.submit(() -> {
                go.await();
                return borrow(book, m).statusCode();
            }));
        }
        go.countDown();

        int created = 0, conflict = 0;
        for (Future<Integer> f : results) {
            int s = f.get();
            if (s == 201) created++;
            else if (s == 409) conflict++;
        }
        pool.shutdown();

        assertEquals(1, created);
        assertEquals(9, conflict);
    }

    @Test
    @EnabledIfSystemProperty(named = "api.rollback-mode", matches = "runtime")
    void runtimeFailureDuringBorrowRollsBack() throws Exception {
        long book = newBook();
        long member = newMember();

        assertEquals(500, borrow(book, member).statusCode());
        var savedBook = call("GET", "/api/books/" + book, null);
        assertTrue(Pattern.compile("\"available\"\\s*:\\s*true").matcher(savedBook.body()).find(),
                savedBook.body());
    }

    @Test
    @EnabledIfSystemProperty(named = "api.rollback-mode", matches = "checked")
    void checkedFailureDuringBorrowRollsBackWhenConfigured() throws Exception {
        long book = newBook();
        long member = newMember();

        assertEquals(500, borrow(book, member).statusCode());
        var savedBook = call("GET", "/api/books/" + book, null);
        assertTrue(Pattern.compile("\"available\"\\s*:\\s*true").matcher(savedBook.body()).find(),
                savedBook.body());
    }

    @Test
    @EnabledIfSystemProperty(named = "api.rollback-mode", matches = "runtime-after-event")
    void runtimeFailureAfterEventRollsBack() throws Exception {
        long book = newBook();
        long member = newMember();

        assertEquals(500, borrow(book, member).statusCode());
        var savedBook = call("GET", "/api/books/" + book, null);
        assertTrue(Pattern.compile("\"available\"\\s*:\\s*true").matcher(savedBook.body()).find(),
                savedBook.body());
    }

    @Test
    void anonymousPostBookIs401() throws Exception {
        assertEquals(401, callAs(null, null, "POST", "/api/books", bookJson()).statusCode());
    }

    @Test
    void studentPostBookIs403() throws Exception {
        assertEquals(403, callAs("student", STU_PASS, "POST", "/api/books", bookJson()).statusCode());
    }

    @Test
    void librarianPostBookIs201() throws Exception {
        assertEquals(201, callAs("librarian", LIB_PASS, "POST", "/api/books", bookJson()).statusCode());
    }

    @Test
    void studentBorrowsIs201() throws Exception {
        long book = newBook();
        long member = newMember();
        var r = callAs("student", STU_PASS, "POST", "/api/loans",
                "{\"bookId\":" + book + ",\"memberId\":" + member + "}");
        assertEquals(201, r.statusCode());
    }

    @Test
    void studentCanReturnOwnLoan() throws Exception {
        long book = newBook();
        long member = newMember("student@campus.edu");
        var loan = callAs("student", STU_PASS, "POST", "/api/loans",
                "{\"bookId\":" + book + ",\"memberId\":" + member + "}");
        assertEquals(201, loan.statusCode());

        long loanId = idFromBody(loan);
        assertEquals(200, callAs("student", STU_PASS, "POST",
                "/api/loans/" + loanId + "/return", null).statusCode());
    }

    @Test
    void studentCannotReturnAnotherMembersLoan() throws Exception {
        long book = newBook();
        long member = newMember();
        var loan = callAs("student", STU_PASS, "POST", "/api/loans",
                "{\"bookId\":" + book + ",\"memberId\":" + member + "}");
        assertEquals(201, loan.statusCode());

        long loanId = idFromBody(loan);
        assertEquals(403, callAs("student", STU_PASS, "POST",
                "/api/loans/" + loanId + "/return", null).statusCode());
    }
}
