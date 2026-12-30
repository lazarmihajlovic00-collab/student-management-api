package com.student.map;

import com.student.auth.JwtService;
import com.student.user.Role;
import com.student.user.User;
import com.student.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs against a real PostGIS database, because H2 does not have the ST_ functions these queries need. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class MapIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGIS = new PostgreSQLContainer<>(
            DockerImageName.parse("postgis/postgis:16-3.4-alpine").asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGIS::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGIS::getUsername);
        registry.add("spring.datasource.password", POSTGIS::getPassword);
    }

    private static final String NAMES = "$.data.features[*].properties.name";

    // Belgrade and Smederevo are inside, Novi Sad and Nis are not.
    private static final String AREA_AROUND_BELGRADE =
            "{\"type\":\"Polygon\",\"coordinates\":[[[20.2,44.5],[21.1,44.5],[21.1,45.0],[20.2,45.0],[20.2,44.5]]]}";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtService jwtService;

    private String adminToken;
    private String userToken;
    private int belgrade;
    private int withoutLocation;

    @BeforeEach
    void setUp() {
        jdbc.execute("TRUNCATE students, departments, users RESTART IDENTITY CASCADE");
        adminToken = tokenFor(Role.ADMIN);
        userToken = tokenFor(Role.USER);

        belgrade = department("BG", 20.476, 44.773);
        withoutLocation = jdbc.queryForObject(
                "INSERT INTO departments (code, name, created_at) VALUES ('NOWHERE', 'Nowhere', now()) RETURNING id",
                Integer.class);

        student("Nis", 21.90, 43.32, belgrade);
        student("Smederevo", 20.93, 44.66, belgrade);
        student("Novi Sad", 19.84, 45.25, withoutLocation);
        jdbc.update("INSERT INTO students (name, email, age, status, created_at) "
                + "VALUES ('Unknown town', 'unknown@example.com', 20, 'ACTIVE', now())");
    }

    @Test
    void listsStudentsWithDistanceToTheirOwnDepartment() throws Exception {
        call(get("/api/map/students"), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath(NAMES, contains("Nis", "Smederevo", "Novi Sad")))
                .andExpect(jsonPath("$.data.type").value("FeatureCollection"))
                .andExpect(jsonPath("$.data.features[1].geometry.coordinates", contains(20.93, 44.66)))
                .andExpect(jsonPath("$.data.features[1].properties.distanceKm", closeTo(38, 1)))
                .andExpect(jsonPath("$.data.features[2].properties.distanceKm", nullValue()));
    }

    @Test
    void radiusSearchReturnsNearestFirstAndMeasuresInKilometres() throws Exception {
        near(belgrade, "30").andExpect(status().isOk()).andExpect(jsonPath("$.data.features").isEmpty());
        near(belgrade, "100").andExpect(jsonPath(NAMES, contains("Smederevo", "Novi Sad")));
        near(belgrade, "300").andExpect(jsonPath(NAMES, contains("Smederevo", "Novi Sad", "Nis")));
    }

    @Test
    void areaSearchReturnsOnlyStudentsInsideThePolygon() throws Exception {
        inArea(AREA_AROUND_BELGRADE).andExpect(status().isOk()).andExpect(jsonPath(NAMES, contains("Smederevo")));
    }

    @Test
    void rejectsBadInputWith400() throws Exception {
        inArea("{\"type\":\"Polygon\",\"coordinates\":[[[20,44],[21,45],[21,44],[20,45],[20,44]]]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("must not cross")));
        inArea("{\"type\":\"Polygon\",\"coordinates\":[[[20,44],[21,44],[21,45],[20,45]]]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("not closed")));
        inArea("{\"type\":\"Polygon\",\"coordinates\":[]}").andExpect(status().isBadRequest());
        inArea("{\"type\":\"Point\",\"coordinates\":[20,44]}").andExpect(status().isBadRequest());

        near(withoutLocation, "10").andExpect(status().isBadRequest());
        near(belgrade, "0").andExpect(status().isBadRequest());
        near(belgrade, "abc").andExpect(status().isBadRequest());
        near(999, "10").andExpect(status().isNotFound());
    }

    @Test
    void homeLocationIsStoredAtTownPrecision() throws Exception {
        int id = jdbc.queryForObject("SELECT id FROM students WHERE name = 'Unknown town'", Integer.class);

        call(put("/api/students/" + id + "/home-location")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"city\":\"Kragujevac\",\"location\":{\"latitude\":44.012345,\"longitude\":20.911111}}"), adminToken)
                .andExpect(status().isOk());

        assertEquals("POINT(20.91 44.01)",
                jdbc.queryForObject("SELECT ST_AsText(home_location) FROM students WHERE id = ?", String.class, id));
    }

    @Test
    void departmentLocationCanBeSetOnlyByAdmin() throws Exception {
        String novisad = "{\"latitude\":45.246,\"longitude\":19.851}";
        String url = "/api/departments/" + withoutLocation + "/location";

        call(put(url).contentType(MediaType.APPLICATION_JSON).content(novisad), userToken).andExpect(status().isForbidden());
        call(put(url).contentType(MediaType.APPLICATION_JSON).content("{\"latitude\":145,\"longitude\":19}"), adminToken)
                .andExpect(status().isBadRequest());
        call(put(url).contentType(MediaType.APPLICATION_JSON).content(novisad), adminToken).andExpect(status().isOk());

        call(get("/api/map/departments"), userToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.features[*].properties.code", contains("BG", "NOWHERE")));
    }

    @Test
    void onlyAdminsSeeWhereStudentsLive() throws Exception {
        call(get("/api/map/students"), userToken).andExpect(status().isForbidden());
        call(get("/api/map/students/near?departmentId=" + belgrade + "&radiusKm=10"), userToken)
                .andExpect(status().isForbidden());
        call(post("/api/map/students/in-area").contentType(MediaType.APPLICATION_JSON).content(AREA_AROUND_BELGRADE), userToken)
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/map/students")).andExpect(status().isForbidden());

        mockMvc.perform(get("/map.html")).andExpect(status().isOk());
        mockMvc.perform(get("/webjars/ol/10.6.1/dist/ol.js")).andExpect(status().isOk());
    }

    @Test
    void radiusSearchCanUseTheSpatialIndex() {
        // With three rows PostgreSQL prefers a full scan; switching that off shows whether the index fits the query.
        String plan = jdbc.execute((java.sql.Connection connection) -> {
            try (var statement = connection.createStatement()) {
                statement.execute("SET enable_seqscan = off");
                var rows = statement.executeQuery("""
                        EXPLAIN SELECT s.id FROM students s
                        WHERE ST_DWithin(CAST(s.home_location AS geography),
                                         CAST(ST_SetSRID(ST_MakePoint(20.476, 44.773), 4326) AS geography), 50000)
                        """);
                var lines = new StringBuilder();
                while (rows.next()) {
                    lines.append(rows.getString(1)).append('\n');
                }
                statement.execute("RESET enable_seqscan");
                return lines.toString();
            }
        });

        assertTrue(plan.contains("idx_students_home_location_geography"), plan);
    }

    private ResultActions near(int departmentId, String radiusKm) throws Exception {
        return call(get("/api/map/students/near")
                .param("departmentId", String.valueOf(departmentId)).param("radiusKm", radiusKm), adminToken);
    }

    private ResultActions inArea(String polygon) throws Exception {
        return call(post("/api/map/students/in-area").contentType(MediaType.APPLICATION_JSON).content(polygon), adminToken);
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + token));
    }

    private String tokenFor(Role role) {
        User user = new User();
        user.setName(role.name());
        user.setEmail(role.name().toLowerCase() + "@example.com");
        user.setPassword("not used, the token is issued directly");
        user.setRole(role);
        return jwtService.generateToken(userRepository.save(user));
    }

    private int department(String code, double longitude, double latitude) {
        return jdbc.queryForObject("INSERT INTO departments (code, name, created_at, location) "
                        + "VALUES (?, ?, now(), ST_SetSRID(ST_MakePoint(?, ?), 4326)) RETURNING id",
                Integer.class, code, code, longitude, latitude);
    }

    private void student(String town, double longitude, double latitude, int departmentId) {
        jdbc.update("INSERT INTO students (name, email, age, status, created_at, department_id, home_city, home_location) "
                        + "VALUES (?, ?, 20, 'ACTIVE', now(), ?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326))",
                town, town.replace(" ", "") + "@example.com", departmentId, town, longitude, latitude);
    }
}
