package com.lendloop.tools;

import com.lendloop.common.RentalPricing;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Development tool (not part of the application): writes the Flyway migration
 * {@code src/main/resources/db/demo/V100__demo_data.sql}, a deterministic demo dataset for a
 * TIET-style campus that is loaded only when the {@code demo} profile is active.
 *
 * <p><b>Every person and record is synthetic.</b> Names are common Indian names combined at
 * random, e-mail addresses use the reserved {@code .test} domain, roll numbers start with
 * {@code DEMO} and every account has {@code demo = TRUE}. Nothing describes a real student.
 * All dates are relative to the moment the migration runs (LOCALTIMESTAMP / CURRENT_DATE), so
 * the data always looks current.</p>
 *
 * <p>Run from {@code backend/}: {@code mvnw -q test-compile exec:java -Dexec.classpathScope=test
 * -Dexec.mainClass=com.lendloop.tools.DemoDataGenerator}</p>
 */
public final class DemoDataGenerator {

    private static final long H = 60;
    private static final long D = 24 * H;

    /** A raw SQL expression (not quoted). */
    private record Expr(String sql) {
    }

    // ---- reference data --------------------------------------------------------------------

    private static final String[][] DEPARTMENTS = {
            {"CSE", "Computer Science and Engineering"},
            {"ECE", "Electronics and Communication Engineering"},
            {"EIE", "Electrical and Instrumentation Engineering"},
            {"ME", "Mechanical Engineering"},
            {"CE", "Civil Engineering"},
            {"CHE", "Chemical Engineering"},
            {"BT", "Biotechnology"},
            {"MATH", "Mathematics"},
            {"PHY", "Physics and Materials Science"},
            {"MBA", "Management Studies"},
            {"SA", "Student Affairs Office"},
    };

    private static final String[][] LOCATIONS = {
            {"Hostel A", "HOSTEL"}, {"Hostel B", "HOSTEL"}, {"Hostel C", "HOSTEL"}, {"Hostel D", "HOSTEL"},
            {"Hostel E", "HOSTEL"}, {"Hostel H", "HOSTEL"}, {"Hostel J", "HOSTEL"}, {"Hostel K", "HOSTEL"},
            {"Central Library", "ACADEMIC"}, {"Main Academic Block", "ACADEMIC"}, {"Computer Centre", "ACADEMIC"},
            {"Mechanical Workshop", "ACADEMIC"}, {"Main Cafeteria", "COMMON"}, {"Sports Complex", "COMMON"},
            {"Student Activity Centre", "COMMON"}, {"Main Gate", "COMMON"},
    };

    private static final int ELEC = 1;
    private static final int BOOKS = 2;
    private static final int LAB = 3;
    private static final int SPORTS = 4;
    private static final int TOOLS = 5;
    private static final int HOSTEL = 6;
    private static final int TRAVEL = 7;
    private static final int HOBBY = 8;
    private static final int CLOTHES = 9;
    private static final int ART = 10;

    private static final String[][] CATEGORIES = {
            {"Electronics", "Laptops, calculators, audio, cameras and gadgets", "laptop", "#6366F1"},
            {"Books & Notes", "Textbooks, reference books, notes and exam prep", "book-open", "#0EA5E9"},
            {"Lab & Engineering", "Lab coats, instruments, kits and drawing tools", "flask-conical", "#14B8A6"},
            {"Sports & Fitness", "Sports gear, fitness equipment and games", "volleyball", "#F59E0B"},
            {"Tools & DIY", "Hand tools, power tools and repair kits", "wrench", "#F97316"},
            {"Hostel Essentials", "Mattresses, fans, lamps, kettles and room gear", "bed-double", "#EC4899"},
            {"Cycles & Travel", "Cycles, bags, tents and trip gear", "bike", "#10B981"},
            {"Music & Hobbies", "Instruments, camera gear, board games and hobby kits", "guitar", "#8B5CF6"},
            {"Clothing & Formals", "Blazers, formal shoes and fest outfits", "shirt", "#EF4444"},
            {"Art & Stationery", "Paints, sketching kits and craft supplies", "palette", "#D946EF"},
    };

    /** key, full name, department, year, hostel, bio. All synthetic. */
    private static final String[][] PEOPLE = {
            {"aarav", "Aarav Sharma", "CSE", "3", "Hostel J", "Third-year CSE. I lend out trip gear and electronics kits; quick replies."},
            {"priya", "Priya Patel", "ECE", "2", "Hostel E", "ECE 2nd year. Usually looking for books and lab stuff."},
            {"rohan", "Rohan Gupta", "ME", "4", "Hostel H", "Final year mech. Power tools and trek gear available."},
            {"ananya", "Ananya Iyer", "BT", "1", "Hostel E", "First year, still setting up my room!"},
            {"kabir", "Kabir Singh", "CSE", "2", "Hostel J", "Music club. Guitar, speaker and badminton gear for rent."},
            {"sneha", "Sneha Reddy", "CHE", "3", "Hostel E", "Chemical engg. Selling my old lab manuals and books."},
            {"arjun", "Arjun Mehta", "EIE", "3", "Hostel C", "Electronics hobbyist. Multimeter and soldering kit available."},
            {"kavya", "Kavya Nair", "CSE", "1", "Hostel E", "Fresher. Happy to lend small stuff."},
            {"ishaan", "Ishaan Khanna", "ME", "2", "Hostel B", null},
            {"meera", "Meera Joshi", "MATH", "2", "Hostel E", "M.Sc. Maths. Books lover."},
            {"aditya", "Aditya Verma", "CE", "4", "Hostel A", "Civil, final year. Clearing out drawing tools before graduation."},
            {"diya", "Diya Kapoor", "ECE", "3", "Hostel E", "Digital design notes and books to share."},
            {"vihaan", "Vihaan Chopra", "CSE", "4", "Hostel K", "Graduating soon, selling my desk setup."},
            {"saanvi", "Saanvi Agarwal", "BT", "2", "Hostel E", null},
            {"reyansh", "Reyansh Bhatia", "ME", "1", "Hostel B", "Board games and tools - just ask."},
            {"aditi", "Aditi Rao", "EIE", "2", "Hostel E", "Arduino and breadboard kits for your projects."},
            {"krish", "Krish Saxena", "CE", "3", "Hostel A", null},
            {"navya", "Navya Pillai", "CHE", "1", "Hostel E", null},
            {"atharv", "Atharv Kulkarni", "CSE", "3", "Hostel K", "Photography club. DSLR and lens for rent with deposit."},
            {"myra", "Myra Dutta", "ECE", "1", "Hostel E", "Music and keyboards."},
            {"vivaan", "Vivaan Menon", "ME", "3", "Hostel H", "Trekking enthusiast."},
            {"tara", "Tara Bose", "PHY", "2", "Hostel E", "Physics books, telescope nights on weekends."},
            {"aryan", "Aryan Mishra", "CSE", "2", "Hostel J", null},
            {"ira", "Ira Chatterjee", "BT", "3", "Hostel E", "Microscope and sketching kits to lend."},
            {"kunal", "Kunal Desai", "MBA", "1", "Hostel D", "MBA 1st year. Formals for placement season."},
            {"riya", "Riya Sen", "ECE", "1", "Hostel E", null},
            {"arnav", "Arnav Pandey", "CE", "2", "Hostel A", null},
            {"mehul", "Mehul Shah", "ME", "1", "Hostel B", null},
            {"vikram", "Vikram Rathore", "CSE", "3", "Hostel C", "Best prices on phones and laptops!!"},
            {"karan", "Karan Malhotra", "ECE", "2", "Hostel B", "Urgent sales, DM fast."},
            {"nikhil", "Nikhil Bansal", "ME", "3", "Hostel H", null},
            {"sahil", "Sahil Arora", "CSE", "2", "Hostel J", "Cables and chargers to lend."},
            {"tanvi", "Tanvi Arora", "BT", "1", "Hostel E", null},
            {"yash", "Yash Thakur", "EIE", "3", "Hostel C", "Gaming controller and cajon for rent."},
            {"mohit", "Mohit Saini", "EIE", "3", "Hostel C", null},
            {"dhruv", "Dhruv Jain", "CHE", "4", "Hostel D", null},
            {"pooja", "Pooja Yadav", "CE", "2", "Hostel E", "Volleyball team."},
            {"harsh", "Harsh Goyal", "ME", "2", "Hostel B", "Gym gear and toolbox."},
            {"simran", "Simran Kaur", "ECE", "3", "Hostel E", null},
            {"jasleen", "Jasleen Kaur", "CSE", "1", "Hostel E", null},
            {"manav", "Manav Sethi", "MBA", "2", "Hostel D", "Event gear: projector and blazer for rent."},
            {"nandini", "Nandini Rawat", "BT", "4", "Hostel E", "Graduating - room stuff for sale."},
            {"parth", "Parth Shukla", "CSE", "4", "Hostel K", "Raspberry Pi and laptop. Moving out in May."},
            {"ritika", "Ritika Sood", "CHE", "2", "Hostel E", "Art supplies and craft kits."},
            {"siddharth", "Siddharth Ghosh", "PHY", "3", "Hostel H", "Cycle and chess set available."},
            {"aanya", "Aanya Mathur", "ECE", "2", "Hostel E", "Fest outfits to lend."},
            {"rahul", "Rahul Bhardwaj", "CE", "3", "Hostel A", "Surveying and measuring tools."},
            {"shreya", "Shreya Kohli", "CSE", "2", "Hostel E", null},
            {"om", "Om Tiwari", "ME", "1", "Hostel B", null},
            {"zoya", "Zoya Khan", "BT", "3", "Hostel E", null},
    };

    /** Photos that ship with the frontend (frontend/public/images/items). */
    private static final java.util.Set<String> IMAGES = java.util.Set.of("acoustic-guitar", "arduino-kit", "atomic-habits",
            "badminton-set", "bicycle", "breadboard-kit", "camping-tent", "canon-dslr", "casio-calculator", "chess-set",
            "clayden-chemistry", "clrs-book", "cordless-drill", "desk-lamp", "drawing-board", "dumbbells", "gate-papers",
            "grewal-maths", "hc-verma", "hdmi-cable", "jbl-speaker", "lab-coat-goggles", "lab-coat-m", "mano-digital-design",
            "measuring-tape", "mech-keyboard", "mini-drafter", "mini-projector", "multimeter", "navy-blazer", "pocket-microscope",
            "power-bank", "raspberry-pi", "screwdriver-set", "soldering-kit", "sony-headphones", "swim-goggles", "toolbox",
            "trekking-backpack", "umbrella", "volleyball");

    // ---- state ------------------------------------------------------------------------------

    private final Random rnd = new Random(20261119L);
    private final Map<String, List<String>> rows = new LinkedHashMap<>();
    private final Map<String, String> columns = new LinkedHashMap<>();
    private final Map<String, Integer> users = new HashMap<>();
    private final Map<String, String> userNames = new HashMap<>();
    private final Map<String, String> userHostel = new HashMap<>();
    private final Map<String, Listing> items = new LinkedHashMap<>();
    private final List<Neg> negotiations = new ArrayList<>();
    private final Map<String, Integer> locations = new HashMap<>();
    private int nextOffer = 1;
    private int nextRental = 1;
    private int nextSale = 1;
    private int nextPayment = 1;
    private int nextComplaint = 1;
    private int qrCounter = 0;

    private static final class Listing {
        int id;
        String key;
        String owner;
        int category;
        String type;
        String title;
        String description;
        String condition;
        Long salePrice;
        Long daily;
        Long weekly;
        long deposit;
        long lateFee;
        int min = 1;
        int max = 7;
        boolean negotiable = true;
        String image;
        String location;
        String note;
        String status = "AVAILABLE";
        String removedReason;
        long createdMin;
        long updatedMin;
    }

    private static final class Neg {
        int id;
        Listing item;
        String buyer;
        long createdMin;
        long lastMin;
        String status = "OPEN";
    }

    public static void main(String[] args) throws IOException {
        Path out = Paths.get(args.length > 0 ? args[0] : "src/main/resources/db/demo/V100__demo_data.sql");
        DemoDataGenerator g = new DemoDataGenerator();
        g.build();
        String header = "-- =====================================================================\n"
                + "--  LendLoop SYNTHETIC demo data (loaded only with the 'demo' profile).\n"
                + "--  Every student and record below is fictional, generated by\n"
                + "--  com.lendloop.tools.DemoDataGenerator. E-mails use the reserved .test\n"
                + "--  domain, roll numbers start with DEMO and accounts have demo = TRUE.\n"
                + "--  Passwords: students Student@123, admins Admin@123.\n"
                + "-- =====================================================================\n\n";
        Files.createDirectories(out.getParent());
        Files.writeString(out, header + g.render() + g.resetSequences(), StandardCharsets.UTF_8);
        System.out.println("wrote " + out + " (" + g.count() + " rows)");
    }

    /** Explicit ids were inserted, so the identity sequences continue after the highest one. */
    private String resetSequences() {
        StringBuilder sb = new StringBuilder();
        for (String t : new String[]{"users", "listings", "negotiations", "offers", "rentals", "sales", "payments", "complaints"}) {
            sb.append("SELECT setval(pg_get_serial_sequence('").append(t).append("', 'id'), (SELECT MAX(id) FROM ")
                    .append(t).append("));\n");
        }
        return sb.toString();
    }

    // ---- SQL helpers --------------------------------------------------------------------------

    private static Expr ago(long minutes) {
        return minutes <= 0 ? new Expr("LOCALTIMESTAMP") : new Expr("LOCALTIMESTAMP - INTERVAL '" + minutes + " minutes'");
    }

    private static Expr ahead(long minutes) {
        return new Expr("LOCALTIMESTAMP + INTERVAL '" + minutes + " minutes'");
    }

    private static Expr day(int offset) {
        if (offset == 0) {
            return new Expr("CURRENT_DATE");
        }
        return new Expr("(CURRENT_DATE " + (offset > 0 ? "+ " : "- ") + Math.abs(offset) + ")");
    }

    /** A clock time on a day relative to today; never in the future. */
    private static Expr at(int dayOffset, int hour, int minute) {
        String ts = "(" + day(dayOffset).sql() + " + TIME '" + String.format("%02d:%02d:00", hour, minute) + "')";
        return dayOffset >= 0 ? new Expr("LEAST(" + ts + ", LOCALTIMESTAMP - INTERVAL '2 minutes')") : new Expr(ts);
    }

    private static Expr plus(Expr base, long minutes) {
        return new Expr("(" + base.sql() + " + INTERVAL '" + minutes + " minutes')");
    }

    /** null, minutes ago (Number) or an expression. */
    private static Expr when(Object t) {
        if (t == null) {
            return null;
        }
        return t instanceof Expr e ? e : ago(((Number) t).longValue());
    }

    private static String literal(Object v) {
        if (v == null) {
            return "NULL";
        }
        if (v instanceof Expr e) {
            return e.sql();
        }
        if (v instanceof Boolean b) {
            return b ? "TRUE" : "FALSE";
        }
        if (v instanceof Number) {
            return v.toString();
        }
        String s = v.toString().replace("'", "''");
        return "'" + s + "'";
    }

    private static BigDecimal money(long rupees) {
        return BigDecimal.valueOf(rupees).setScale(2);
    }

    private void row(String table, String cols, Object... values) {
        columns.putIfAbsent(table, cols);
        StringBuilder sb = new StringBuilder("(");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(literal(values[i]));
        }
        rows.computeIfAbsent(table, k -> new ArrayList<>()).add(sb.append(')').toString());
    }

    private String render() {
        StringBuilder sb = new StringBuilder("-- ---------------------------------------------------------------------\n"
                + "--  Synthetic demo data\n"
                + "-- ---------------------------------------------------------------------\n");
        for (Map.Entry<String, List<String>> e : rows.entrySet()) {
            List<String> list = e.getValue();
            for (int start = 0; start < list.size(); start += 200) {
                sb.append("INSERT INTO ").append(e.getKey()).append(" (").append(columns.get(e.getKey())).append(") VALUES\n");
                int end = Math.min(list.size(), start + 200);
                for (int i = start; i < end; i++) {
                    sb.append(' ').append(list.get(i)).append(i == end - 1 ? ";\n" : ",\n");
                }
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    private int count() {
        return rows.values().stream().mapToInt(List::size).sum();
    }

    private int uid(String key) {
        Integer id = users.get(key);
        if (id == null) {
            throw new IllegalArgumentException("unknown person " + key);
        }
        return id;
    }

    private String name(String key) {
        return userNames.get(key);
    }

    private String token() {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            sb.append(alphabet.charAt(rnd.nextInt(alphabet.length())));
        }
        qrCounter++;
        return sb.toString();
    }

    // ---- build --------------------------------------------------------------------------------

    private void build() {
        reference();
        people();
        listings();
        stories();
        browsing();
        trustAndSafety();
        flush();
    }

    /** Departments, places and categories come from the V2 migration, in the same order (ids 1, 2, ...). */
    private void reference() {
        for (int i = 0; i < LOCATIONS.length; i++) {
            locations.put(LOCATIONS[i][0], i + 1);
        }
    }

    private static int department(String code) {
        for (int i = 0; i < DEPARTMENTS.length; i++) {
            if (DEPARTMENTS[i][0].equals(code)) {
                return i + 1;
            }
        }
        throw new IllegalArgumentException(code);
    }

    private static final String USER_COLS = "id, roll_number, full_name, email, password_hash, phone, department_id, "
            + "year_of_study, hostel_id, bio, role, status, trust_category, verification_status, "
            + "listing_restricted_until, trading_restricted_until, demo, created_at, last_login_at";

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    private void people() {
        String adminHash = encoder.encode("Admin@123");
        row("users", USER_COLS, 1, null, "Kavita Menon", "admin@thapar.test", adminHash, "+91 98140 10001", department("SA"),
                null, null, "Student Affairs Office - LendLoop administrator (demo account).", "ADMIN", "ACTIVE", "NORMAL",
                "VERIFIED", null, null, true, ago(420 * D), ago(30));
        row("users", USER_COLS, 2, null, "Rajat Sinha", "safety@thapar.test", adminHash, "+91 98140 10002", department("SA"),
                null, null, "Trust & Safety reviewer (demo account).", "ADMIN", "ACTIVE", "NORMAL",
                "VERIFIED", null, null, true, ago(380 * D), ago(3 * H));
        users.put("admin", 1);
        users.put("safety", 2);
        userNames.put("admin", "Kavita Menon");
        userNames.put("safety", "Rajat Sinha");

        Map<String, Integer> seqPerYear = new HashMap<>();
        for (int i = 0; i < PEOPLE.length; i++) {
            String[] p = PEOPLE[i];
            int id = i + 3;
            users.put(p[0], id);
            userNames.put(p[0], p[1]);
            userHostel.put(p[0], p[4]);
            int year = Integer.parseInt(p[3]);
            int intake = 26 - year;
            int seq = seqPerYear.merge(String.valueOf(intake), 1, Integer::sum);
            String roll = String.format("DEMO%02d%03d", intake, 100 + seq);
            String email = p[1].toLowerCase(Locale.ROOT).replace(' ', '.') + "@thapar.test";
            String phone = p[0].equals("tanvi") ? phoneOf(users.get("sahil") - 3) : phoneOf(i);
            String status = "ACTIVE";
            String trust = "NORMAL";
            Expr listingRestriction = null;
            switch (p[0]) {
                case "aarav", "priya" -> trust = "TRUSTED";
                case "vikram" -> {
                    trust = "UNDER_INVESTIGATION";
                    listingRestriction = ahead(11 * D);
                }
                case "karan" -> {
                    trust = "CONFIRMED_VIOLATION";
                    status = "SUSPENDED";
                }
                case "nikhil" -> trust = "FLAGGED";
                default -> {
                }
            }
            boolean pending = p[0].equals("riya") || p[0].equals("arnav") || p[0].equals("mehul");
            long joined = (year * 330L - 200 + rnd.nextInt(60)) * D;
            if (joined < 6 * D) {
                joined = (6 + rnd.nextInt(10)) * D;
            }
            if (pending) {
                joined = (2 + rnd.nextInt(3)) * D;
            }
            String vStatus = p[0].equals("mehul") ? "REJECTED" : pending ? "PENDING" : "VERIFIED";
            String hash = encoder.encode("Student@123");
            row("users", USER_COLS, id, roll, p[1], email, hash, phone, department(p[2]), year, locations.get(p[4]), p[5],
                    "STUDENT", status, trust, vStatus, listingRestriction, null, true, ago(joined),
                    ago(rnd.nextInt(5 * (int) D) + 20));

            boolean manual = p[0].equals("kunal") || p[0].equals("manav") || p[0].equals("zoya");
            String method = vStatus.equals("PENDING") ? null : (manual || vStatus.equals("REJECTED")) ? "ADMIN_MANUAL" : "EMAIL_OTP";
            row("student_verifications", "user_id, method, verified_at, reviewed_by, notes, created_at",
                    id, method, vStatus.equals("VERIFIED") ? ago(joined - 15) : null,
                    manual || vStatus.equals("REJECTED") ? 1 : null,
                    vStatus.equals("VERIFIED") ? (manual ? "Verified with college ID card at the Student Affairs desk"
                            : "College e-mail confirmed with a one-time code")
                            : vStatus.equals("REJECTED") ? "Roll number on the form does not match the ID card shown" : null,
                    ago(joined));
            if (manual) {
                audit(1, p[0], null, null, "VERIFY_STUDENT", "Verified with college ID card at the Student Affairs desk", null,
                        joined - 30);
            }
            if (vStatus.equals("REJECTED")) {
                audit(1, p[0], null, null, "REJECT_VERIFICATION", "Roll number on the form does not match the ID card shown",
                        null, joined - 600);
                notify(p[0], "VERIFICATION", "Verification not approved", "Your student verification was not approved: "
                        + "Roll number on the form does not match the ID card shown. Visit the Student Affairs desk with your ID card.",
                        null, null, null, null, null, joined - 600, false);
            }
            if (!pending) {
                notify(p[0], "SYSTEM", "Welcome to LendLoop", "Rent, buy or borrow from students on campus. "
                        + "Verify your college e-mail to start trading.", null, null, null, null, null, joined, true);
            }
        }
        notify("riya", "SYSTEM", "Welcome to LendLoop", "Rent, buy or borrow from students on campus. Verify your college "
                + "e-mail to start trading.", null, null, null, null, null, 2 * D, false);
    }

    private static String phoneOf(int index) {
        long n = 9810020000L + index * 7919L;
        String s = String.valueOf(n);
        return "+91 " + s.substring(0, 5) + " " + s.substring(5);
    }

    // ---- listings ---------------------------------------------------------------------------------

    private Listing base(String key, String owner, int cat, String title, String cond, String image, int daysAgo, String desc) {
        Listing l = new Listing();
        l.id = items.size() + 1;
        l.key = key;
        l.owner = owner;
        l.category = cat;
        l.title = title;
        l.condition = cond;
        l.image = image == null || !IMAGES.contains(image) ? null : "res:images/items/" + image + ".png";
        l.createdMin = daysAgo * D + rnd.nextInt(600);
        l.updatedMin = l.createdMin;
        l.description = desc;
        l.location = userHostel.get(owner);
        l.note = "Room " + (100 + rnd.nextInt(320));
        items.put(key, l);
        return l;
    }

    private Listing sale(String key, String owner, int cat, String title, long price, boolean negotiable, String cond,
                         String image, int daysAgo, String desc) {
        Listing l = base(key, owner, cat, title, cond, image, daysAgo, desc);
        l.type = "SALE";
        l.salePrice = price;
        l.negotiable = negotiable;
        l.min = 1;
        l.max = 1;
        return l;
    }

    private Listing rent(String key, String owner, int cat, String title, long daily, Long weekly, long deposit, long late,
                         int min, int max, String cond, String image, int daysAgo, String desc) {
        Listing l = base(key, owner, cat, title, cond, image, daysAgo, desc);
        l.type = "RENT";
        l.daily = daily;
        l.weekly = weekly;
        l.deposit = deposit;
        l.lateFee = late;
        l.min = min;
        l.max = max;
        return l;
    }

    private Listing free(String key, String owner, int cat, String title, int max, long deposit, String cond, String image,
                         int daysAgo, String desc) {
        Listing l = base(key, owner, cat, title, cond, image, daysAgo, desc);
        l.type = "FREE";
        l.negotiable = false;
        l.max = max;
        l.deposit = deposit;
        return l;
    }

    private Listing item(String key) {
        Listing l = items.get(key);
        if (l == null) {
            throw new IllegalArgumentException("unknown listing " + key);
        }
        return l;
    }

    private void listings() {
        // Electronics
        sale("casio", "aarav", ELEC, "Casio FX-991EX scientific calculator", 1500, true, "LIKE_NEW", "casio-calculator", 12,
                "Used for two semesters, all 552 functions work. Comes with the original cover. Allowed in most exams.");
        rent("jbl", "kabir", ELEC, "JBL Flip 5 Bluetooth speaker", 120, 600L, 2000, 60, 1, 7, "GOOD", "jbl-speaker", 48,
                "Loud and waterproof, 10+ hours battery. Perfect for hostel nights and club events. Charging cable included.");
        rent("dslr", "atharv", ELEC, "Canon EOS 1500D DSLR with 18-55mm lens", 450, 2200L, 8000, 200, 1, 7, "GOOD", "canon-dslr", 55,
                "24MP DSLR with kit lens, 2 batteries and a 32GB card. Great for fests and project shoots. Handle with care.");
        sale("keyboard", "aryan", ELEC, "Logitech G413 mechanical keyboard", 3200, true, "GOOD", "mech-keyboard", 9,
                "Romer-G tactile switches, red backlight, USB passthrough. Selling because I moved to a laptop-only setup.");
        free("powerbank", "kavya", ELEC, "Mi 20000 mAh power bank", 3, 0, "GOOD", "power-bank", 20,
                "Two USB ports, fast charging. Borrow it for trips or long lab days - just bring it back charged.");
        rent("rpi", "parth", ELEC, "Raspberry Pi 4 (4GB) starter kit", 150, 700L, 3000, 80, 2, 14, "LIKE_NEW", "raspberry-pi", 40,
                "Pi 4 with case, fan, 32GB SD card (Raspberry Pi OS) and power adapter. Ideal for IoT and minor projects.");
        rent("projector", "manav", ELEC, "Portable mini projector (1080p input)", 300, 1500L, 4000, 150, 1, 5, "GOOD", "mini-projector", 33,
                "HDMI and USB input, 120-inch throw. Used it for movie nights and society events. Tripod included.");
        free("hdmi", "sahil", ELEC, "HDMI cable (2 m)", 7, 0, "GOOD", "hdmi-cable", 26,
                "Standard HDMI cable for presentations or connecting a laptop to a monitor.");
        sale("monitor", "vihaan", ELEC, "Dell 24-inch IPS monitor (P2419H)", 6500, true, "GOOD", "dell-monitor", 7,
                "Full HD IPS, height-adjustable stand, HDMI + DP cables included. Graduating, so it has to go.");
        sale("mouse", "shreya", ELEC, "Logitech wireless mouse (M235)", 450, false, "GOOD", "wireless-mouse", 15,
                "Smooth tracking, battery lasts months. Nano receiver included.");
        sale("laptop", "parth", ELEC, "Lenovo IdeaPad Slim 3 (i5, 8GB, 512GB SSD)", 28000, true, "GOOD", "lenovo-laptop", 6,
                "11th gen i5, 8GB RAM, 512GB SSD, 15.6-inch FHD. Battery health 86%. Bill and charger available. No scratches on screen.");
        sale("headphones", "vihaan", ELEC, "Sony WH-1000XM4 noise-cancelling headphones", 14500, true, "LIKE_NEW", "sony-headphones", 10,
                "Industry-leading ANC, 30 hr battery, carry case and cables included. Bought last year, rarely used.");
        rent("drone", "vihaan", ELEC, "DJI Mini 2 drone", 900, null, 15000, 400, 1, 3, "GOOD", "dji-drone", 18,
                "4K camera, 3 batteries, extra propellers. Only for open-ground flying - follow campus rules. ID required at pickup.");
        sale("pendrive", "jasleen", ELEC, "SanDisk 64GB USB 3.0 pen drive", 350, false, "LIKE_NEW", "pen-drive", 4,
                "Fast USB 3.0, barely used.");
        sale("smartwatch", "simran", ELEC, "Noise ColorFit smartwatch", 2200, true, "GOOD", "smartwatch", 75,
                "Heart-rate, SpO2, 7-day battery. Strap slightly worn.");
        sale("headset", "krish", ELEC, "boAt Rockerz 450 headset", 800, true, "GOOD", "boat-headset", 30,
                "Bluetooth over-ear headset with mic. Works perfectly.");
        rent("controller", "yash", ELEC, "Xbox wireless controller", 80, 400L, 1000, 40, 1, 7, "GOOD", "xbox-controller", 34,
                "Works with PC and Xbox. AA batteries included.");
        free("fx82", "mohit", ELEC, "Casio fx-82MS calculator", 7, 0, "FAIR", "fx82-calculator", 36,
                "Basic scientific calculator for quizzes and labs.");

        // Books & notes
        sale("clrs", "atharv", BOOKS, "Introduction to Algorithms (CLRS, 3rd edition)", 950, true, "GOOD", "clrs-book", 35,
                "Some highlighting in the DP and graph chapters. Must-have for DSA and interview prep.");
        sale("grewal", "aditya", BOOKS, "Higher Engineering Mathematics - B.S. Grewal", 450, true, "FAIR", "grewal-maths", 40,
                "Covers all first and second year maths. A few pencil marks.");
        free("mano", "diya", BOOKS, "Digital Design - M. Morris Mano", 14, 0, "GOOD", "mano-digital-design", 45,
                "Borrow for the semester's digital electronics course. Please don't write in it.");
        sale("hcverma", "tara", BOOKS, "Concepts of Physics Vol 1 & 2 - H.C. Verma", 600, true, "GOOD", "hc-verma", 38,
                "Both volumes, clean pages.");
        free("gate", "vihaan", BOOKS, "GATE CSE previous year papers (topic-wise)", 21, 0, "GOOD", "gate-papers", 25,
                "Solved papers with explanations. Borrow while preparing.");
        free("habits", "meera", BOOKS, "Atomic Habits - James Clear", 14, 0, "LIKE_NEW", "atomic-habits", 30,
                "Great read. Paperback.");
        rent("clayden", "sneha", BOOKS, "Organic Chemistry - Clayden (2nd edition)", 20, 100L, 800, 10, 3, 30, "GOOD", "clayden-chemistry", 42,
                "Expensive reference book - rent it for the exam season instead of buying.");
        sale("meriam", "krish", BOOKS, "Engineering Mechanics: Statics - Meriam", 500, true, "GOOD", "meriam-mechanics", 72,
                "First-year mechanics textbook with solved examples.");
        free("dsanotes", "aarav", BOOKS, "Handwritten DSA notes (2nd-year course)", 10, 0, "GOOD", "dsa-notes", 24,
                "Clean handwritten notes covering trees, graphs and DP with solved questions.");
        sale("letusc", "kavya", BOOKS, "Let Us C - Yashavant Kanetkar", 200, false, "GOOD", "let-us-c", 28,
                "Classic C programming book for first year.");
        sale("forouzan", "simran", BOOKS, "Data Communications and Networking - Forouzan", 550, true, "GOOD", "forouzan-book", 22,
                "5th edition, good condition.");
        rent("cengel", "rohan", BOOKS, "Thermodynamics - Cengel and Boles", 15, 80L, 600, 10, 3, 30, "GOOD", "cengel-thermo", 50,
                "Rent it for the thermo course instead of buying a new copy.");
        sale("labmanuals", "sneha", BOOKS, "Chemical engineering lab manuals (2nd year set)", 300, true, "GOOD", "lab-manuals", 26,
                "Complete set of 2nd-year lab manuals with observations filled in pencil.");

        // Lab & engineering
        sale("labcoat", "ananya", LAB, "Lab coat (size M)", 250, false, "LIKE_NEW", "lab-coat-m", 6, "Worn twice. Cotton, full sleeves.");
        free("labkit", "navya", LAB, "Lab coat + safety goggles combo", 14, 0, "GOOD", "lab-coat-goggles", 19,
                "For chemistry labs. Washed and clean.");
        rent("multimeter", "arjun", LAB, "Digital multimeter (DT-830D)", 40, 180L, 800, 20, 1, 14, "GOOD", "multimeter", 44,
                "Measures voltage, current, resistance and continuity. Probes included.");
        sale("drafter", "aditya", LAB, "Mini drafter (Omega)", 400, true, "GOOD", "mini-drafter", 39,
                "Engineering drawing essential. Scale calibrated.");
        sale("board", "krish", LAB, "Drawing board (A2) with clips", 350, true, "FAIR", "drawing-board", 31,
                "Sturdy board for engineering graphics sheets.");
        free("microscope", "ira", LAB, "Pocket microscope 60-120x", 7, 300, "GOOD", "pocket-microscope", 27,
                "LED-lit pocket microscope for field work. Small refundable deposit.");
        sale("breadboard", "aarav", LAB, "Breadboard + 65 jumper wires kit", 300, true, "GOOD", "breadboard-kit", 5,
                "830-point breadboard with male-male jumper wires. Perfect for circuit labs.");
        rent("arduino", "aarav", LAB, "Arduino Uno starter kit (sensors + LCD)", 60, 300L, 1200, 30, 1, 10, "GOOD", "arduino-kit", 22,
                "Arduino Uno, LCD, ultrasonic and IR sensors, servo, LEDs and resistors in an organiser box.");
        rent("soldering", "arjun", LAB, "Soldering iron kit (60W)", 50, 250L, 500, 25, 1, 7, "GOOD", "soldering-kit", 41,
                "Temperature-adjustable iron, stand, solder wire and desoldering pump.");
        free("vernier", "rahul", LAB, "Vernier caliper (0-150 mm)", 7, 0, "GOOD", "vernier-caliper", 23,
                "Stainless steel caliper for workshop and lab measurements.");

        // Sports
        rent("badminton", "kabir", SPORTS, "Yonex badminton racquet pair + shuttles", 50, 250L, 1000, 30, 1, 7, "GOOD", "badminton-set", 37,
                "Two Yonex racquets with covers and a tube of shuttles.");
        free("volleyball", "pooja", SPORTS, "Nivia volleyball", 5, 0, "GOOD", "volleyball", 29, "Match ball, holds air well.");
        sale("dumbbells", "harsh", SPORTS, "Adjustable dumbbell set (10 kg)", 1200, true, "GOOD", "dumbbells", 24,
                "Two rods with plates and locks. Good for room workouts.");
        rent("cricket", "rohan", SPORTS, "Cricket kit bag (bat, pads, gloves, helmet)", 100, 500L, 2000, 50, 1, 5, "GOOD", "cricket-kit", 46,
                "Complete kit for inter-hostel matches.");
        free("chess", "siddharth", SPORTS, "Tournament chess set with clock", 7, 0, "GOOD", "chess-set", 32,
                "Roll-up board, weighted pieces and a digital clock.");
        sale("goggles", "zoya", SPORTS, "Speedo swimming goggles", 300, false, "LIKE_NEW", "swim-goggles", 14, "Anti-fog, used twice.");
        sale("shoes", "om", SPORTS, "Running shoes (UK 9)", 1800, true, "GOOD", "running-shoes", 17,
                "Cushioned running shoes, about 150 km on them.");

        // Tools
        rent("drill", "rohan", TOOLS, "Bosch cordless drill (12V)", 150, 700L, 3000, 100, 1, 7, "GOOD", "cordless-drill", 52,
                "Two batteries, charger and a 20-piece bit set. For project work and room fixes.");
        free("screwdrivers", "reyansh", TOOLS, "31-in-1 screwdriver set", 7, 0, "GOOD", "screwdriver-set", 21,
                "Precision bits for laptops and phones.");
        free("tape", "rahul", TOOLS, "Measuring tape (5 m)", 7, 0, "GOOD", "measuring-tape", 30, "Steel tape with lock.");
        rent("toolbox", "harsh", TOOLS, "Basic toolbox (hammer, pliers, spanners)", 40, 200L, 800, 20, 1, 7, "GOOD", "toolbox", 19,
                "Everything for small repairs.");
        sale("gluegun", "ritika", TOOLS, "Glue gun + craft kit", 350, true, "GOOD", "glue-gun", 12, "Glue gun with 20 sticks and craft cutter.");
        sale("extension", "kunal", TOOLS, "4-socket extension board with surge protection", 300, false, "GOOD", "extension-board", 8,
                "2 m cord, individual switches.");

        // Hostel essentials
        sale("mattress", "parth", HOSTEL, "Single mattress (6 x 3 ft, 4 inch)", 1500, true, "GOOD", "mattress", 21,
                "Foam mattress, always used with a cover. Pick up from Hostel K.");
        sale("fan", "nandini", HOSTEL, "Usha table fan", 900, true, "GOOD", "table-fan", 40, "Three speeds, oscillation works.");
        sale("fridge", "manav", HOSTEL, "Mini fridge (50 L)", 5500, true, "GOOD", "mini-fridge", 5,
                "Compact fridge for the room. Check your hostel rules before buying.");
        sale("kettle", "ira", HOSTEL, "Electric kettle (1.5 L)", 600, true, "GOOD", "electric-kettle", 11, "Auto shut-off, cleaned.");
        sale("lamp", "kavya", HOSTEL, "LED study lamp (3 brightness levels)", 500, false, "LIKE_NEW", "desk-lamp", 13,
                "USB-powered desk lamp, flexible neck.");
        sale("beanbag", "tara", HOSTEL, "XL bean bag with filling", 1200, true, "GOOD", "bean-bag", 16, "Washable cover, refilled last month.");
        sale("chair", "nandini", HOSTEL, "Study chair with arm rests", 1800, true, "GOOD", "study-chair", 9, "Comfortable for long study hours.");
        free("umbrella", "navya", HOSTEL, "Large umbrella", 3, 0, "GOOD", "umbrella", 24, "For the monsoon dash to class.");
        rent("cooler", "diya", HOSTEL, "Personal air cooler (20 L)", 100, 500L, 1500, 50, 3, 30, "GOOD", "room-cooler", 15,
                "Keeps the room cool in May. Rent for the exam season.");

        // Cycles & travel
        sale("cycle", "aditya", TRAVEL, "Hero Sprint geared cycle (21 speed)", 4500, true, "GOOD", "bicycle", 27,
                "Shimano gears, new tyres last semester. Lock included.");
        rent("firefox", "siddharth", TRAVEL, "Firefox cycle for rent", 60, 300L, 2500, 50, 1, 14, "GOOD", "geared-cycle", 58,
                "Get around campus quickly. Bring it back with air in the tyres.");
        rent("backpack", "rohan", TRAVEL, "Trekking backpack (60 L)", 80, 400L, 1500, 40, 2, 14, "GOOD", "trekking-backpack", 49,
                "Rain cover and hip belt included.");
        rent("tent", "aarav", TRAVEL, "3-person camping tent", 120, 600L, 2500, 100, 2, 10, "GOOD", "camping-tent", 50,
                "Waterproof dome tent with stakes. Sets up in 10 minutes.");
        rent("suitcase", "saanvi", TRAVEL, "Large trolley suitcase", 60, 300L, 1500, 30, 2, 21, "GOOD", "suitcase", 18,
                "For home trips and internships.");
        free("poles", "vivaan", TRAVEL, "Trekking poles (pair)", 10, 0, "GOOD", "trekking-poles", 20, "Adjustable aluminium poles.");
        sale("lock", "om", TRAVEL, "Cycle lock with keys", 250, false, "GOOD", "cycle-lock", 10, "Steel cable lock, 2 keys.");

        // Music & hobbies
        rent("guitar", "kabir", HOBBY, "Yamaha F310 acoustic guitar", 100, 500L, 3000, 100, 1, 10, "GOOD", "acoustic-guitar", 55,
                "Great beginner guitar, new strings. Gig bag and capo included.");
        sale("casiokeys", "myra", HOBBY, "Casio CT-S300 keyboard (61 keys)", 7500, true, "LIKE_NEW", "casio-keyboard", 19,
                "Touch-sensitive keys, adapter and stand included.");
        rent("cajon", "yash", HOBBY, "Cajon drum", 80, 400L, 1500, 40, 1, 7, "GOOD", "cajon", 34, "Snare-wire cajon for jam sessions.");
        rent("lens", "atharv", HOBBY, "Canon 50mm f/1.8 STM lens", 200, 1000L, 4000, 100, 1, 7, "LIKE_NEW", "camera-lens", 29,
                "Portrait lens for EF/EF-S mounts.");
        free("boardgames", "reyansh", HOBBY, "Board games bundle (Catan + Uno + Codenames)", 5, 0, "GOOD", "board-games", 26,
                "For weekend game nights. All pieces counted.");
        rent("telescope", "tara", HOBBY, "Beginner telescope (70 mm refractor)", 150, 700L, 3000, 100, 1, 5, "GOOD", "telescope", 39,
                "With tripod and two eyepieces. Ask me for star-gazing tips!");

        // Clothing & formals
        rent("blazer", "manav", CLOTHES, "Navy blazer (size 40)", 150, 700L, 1500, 100, 1, 5, "LIKE_NEW", "navy-blazer", 44,
                "Dry-cleaned after every use. Perfect for placement interviews.");
        rent("formalshoes", "kunal", CLOTHES, "Black formal shoes (UK 8)", 80, 400L, 1000, 50, 1, 5, "GOOD", "formal-shoes", 30,
                "Polished leather shoes for interviews and presentations.");
        sale("hoodie", "shreya", CLOTHES, "College fest hoodie (L)", 500, true, "LIKE_NEW", "fest-hoodie", 11, "Never washed, wrong size.");
        rent("kurta", "aanya", CLOTHES, "Ethnic kurta set (M) for cultural fest", 100, null, 800, 50, 1, 4, "LIKE_NEW", "ethnic-kurta", 21,
                "Embroidered kurta with dupatta. Dry-cleaned.");
        sale("sunglasses", "zoya", CLOTHES, "Polarised sunglasses", 600, true, "GOOD", "sunglasses", 13, "UV400, case included.");

        // Art & stationery
        sale("paints", "ritika", ART, "Acrylic paint set + brushes", 400, true, "GOOD", "paint-set", 12, "24 colours, 6 brushes.");
        free("sketchkit", "ira", ART, "Sketching kit (charcoal + pencils)", 10, 0, "GOOD", "sketch-kit", 22, "Graphite pencils, charcoal and erasers.");

        // Suspicious listings (part of the Trust & Safety demo)
        sale("iphone", "vikram", ELEC, "iPhone 13 128GB (sealed box)", 18000, true, "NEW", "iphone", 6,
                "Brand new sealed iPhone 13 at half price!! Pay advance on UPI to reserve, delivery in 2 days.");
        Listing copyHeadphones = sale("copyheadphones", "vikram", ELEC, "Sony WH-1000XM4 noise-cancelling headphones", 6000, true,
                "LIKE_NEW", "sony-headphones", 4, item("headphones").description);
        copyHeadphones.note = "DM for location";
        Listing copyLaptop = sale("copylaptop", "vikram", ELEC, "Lenovo IdeaPad Slim 3 (i5, 8GB, 512GB SSD)", 12000, true,
                "GOOD", "lenovo-laptop", 3, item("laptop").description);
        copyLaptop.note = "DM for location";
        Listing macbook = sale("macbook", "karan", ELEC, "MacBook Air M1 - urgent sale", 22000, true, "LIKE_NEW", "macbook", 26,
                "Urgent sale, leaving campus. Advance payment only, no meetups.");
        macbook.status = "REMOVED";
        macbook.removedReason = "Fake listing confirmed: the photos were copied from an online store and the seller asked for advance payment.";
        Listing oneplus = sale("oneplus", "karan", ELEC, "OnePlus Nord CE (new, unopened)", 9000, true, "NEW", "oneplus", 24,
                "New phone, unopened. Advance payment only.");
        oneplus.status = "REMOVED";
        oneplus.removedReason = "Removed together with the seller's other fake listing (CASE-0007).";

        // Paused and expired listings
        item("habits").status = "PAUSED";
        item("shoes").status = "PAUSED";
        Listing meriam = item("meriam");
        meriam.status = "EXPIRED";
        Listing watch = item("smartwatch");
        watch.status = "EXPIRED";
        for (String k : new String[]{"iphone", "copyheadphones", "copylaptop"}) {
            item(k).status = "PAUSED";
        }
        item("labmanuals").location = "Central Library";
        item("dsanotes").location = "Central Library";
        item("projector").location = "Student Activity Centre";
        item("cricket").location = "Sports Complex";
        item("badminton").location = "Sports Complex";
        item("drill").location = "Mechanical Workshop";
        item("rpi").location = "Computer Centre";
    }

    // ---- deals ----------------------------------------------------------------------------------------

    private final Map<String, Neg> negIndex = new HashMap<>();

    /** One conversation per listing and student (database unique key): repeated deals reuse it. */
    private Neg negotiation(String itemKey, String buyer, long createdMin) {
        Neg existing = negIndex.get(itemKey + ":" + buyer);
        if (existing != null) {
            existing.createdMin = Math.max(existing.createdMin, createdMin);
            touch(existing, createdMin);
            return existing;
        }
        Neg n = new Neg();
        n.id = negotiations.size() + 1;
        n.item = item(itemKey);
        n.buyer = buyer;
        n.createdMin = createdMin;
        n.lastMin = createdMin;
        negotiations.add(n);
        negIndex.put(itemKey + ":" + buyer, n);
        return n;
    }

    private void touch(Neg n, long min) {
        n.lastMin = Math.min(n.lastMin, min);
    }

    private void msg(Neg n, String sender, long min, String body) {
        row("messages", "negotiation_id, sender_id, body, created_at, read_at", n.id, uid(sender), body, ago(min),
                min > 3 * H ? ago(min - 25) : null);
        touch(n, min);
    }

    private static final String OFFER_COLS = "id, negotiation_id, made_by, amount, start_date, end_date, message, status, "
            + "parent_offer_id, expires_at, responded_at, created_at";

    private int offer(Neg n, String by, long amount, Integer startOffset, Integer endOffset, String message, String status,
                      Integer parent, long createdMin, Long respondedMin) {
        int id = nextOffer++;
        row("offers", OFFER_COLS, id, n.id, uid(by), money(amount), startOffset == null ? null : day(startOffset),
                endOffset == null ? null : day(endOffset), message, status, parent,
                createdMin > 48 * H ? ago(createdMin - 48 * H) : ahead(48 * H - createdMin),
                respondedMin == null ? null : ago(respondedMin), ago(createdMin));
        touch(n, respondedMin != null ? respondedMin : createdMin);
        return id;
    }

    private static final String RENTAL_COLS = "id, listing_id, renter_id, negotiation_id, offer_id, kind, start_date, end_date, "
            + "rental_charge, security_deposit, late_fee_daily, late_fee_charged, deposit_deduction, deduction_reason, "
            + "deposit_status, status, picked_up_at, returned_at, cancelled_by, cancel_reason, reminder_sent_at, "
            + "overdue_notified_at, created_at";

    private static final String PAYMENT_COLS = "id, receipt_no, rental_id, sale_id, payer_id, payee_id, purpose, amount, "
            + "method, status, reference, created_at, paid_at";

    private int payment(Integer rental, Integer sale, String payer, String payee, String purpose, long amount, String method,
                        String status, Object created, Object paid) {
        int id = nextPayment++;
        Expr paidAt = when(paid);
        Expr receipt = paidAt == null || status.equals("PENDING") || status.equals("CANCELLED") ? null
                : new Expr("'LL-' || EXTRACT(YEAR FROM " + paidAt.sql() + ")::int || '-" + String.format("%06d", id) + "'");
        String reference = "SIMULATED_UPI".equals(method) ? "SIM" + String.format("%010d", Math.abs(rnd.nextLong()) % 10_000_000_000L) : null;
        row("payments", PAYMENT_COLS, id, receipt, rental, sale, uid(payer), uid(payee), purpose, money(amount), method, status,
                reference, when(created), paidAt);
        return id;
    }

    private void qr(Integer rental, Integer sale, String purpose, String status, Object generated, Object verified, String verifier) {
        row("handoff_codes", "rental_id, sale_id, purpose, token, status, generated_at, verified_at, verified_by",
                rental, sale, purpose, token(), status, when(generated), when(verified),
                verifier == null ? null : uid(verifier));
    }

    private void review(Integer rental, Integer sale, String reviewer, String reviewee, String role, int rating, String comment,
                        long min) {
        row("reviews", "rental_id, sale_id, reviewer_id, reviewee_id, reviewee_role, rating, comment, created_at",
                rental, sale, uid(reviewer), uid(reviewee), role, rating, comment, ago(min));
        notify(reviewee, "REVIEW_RECEIVED", "New review", name(reviewer) + " rated you " + rating + " star"
                + (rating == 1 ? "" : "s") + ".", null, null, rental, sale, null, min, true);
    }

    private static final String NOTIFY_COLS = "user_id, type, title, message, listing_id, negotiation_id, rental_id, sale_id, "
            + "complaint_id, read, created_at";

    private void notify(String user, String type, String title, String message, Integer item, Integer negotiation,
                        Integer rental, Integer sale, Integer complaint, long min, boolean read) {
        row("notifications", NOTIFY_COLS, uid(user), type, title, message, item, negotiation, rental, sale, complaint,
                read, ago(min));
    }

    /** Price agreed for a rental: the calculated rent, sometimes bargained down a little. */
    private long rentFor(Listing l, int days) {
        return RentalPricing.cost(money(l.daily), l.weekly == null ? null : money(l.weekly), days).longValue();
    }

    /**
     * A complete rental or free loan story.
     *
     * @param startOffset   start date relative to today (negative = past)
     * @param state         RETURNED, ACTIVE, AWAITING_PICKUP or CANCELLED
     * @param returnOffset  for RETURNED: return date relative to today
     * @param damage        deposit deduction for damage (RETURNED only)
     * @param cancelledBy   for CANCELLED: who cancelled
     */
    private int rental(String itemKey, String renter, int startOffset, int days, Long agreed, String state, Integer returnOffset,
                       long damage, String damageReason, String cancelledBy, String cancelReason, String payMethod,
                       int renterRating, int ownerRating, String renterComment, String ownerComment, String opening) {
        Listing l = item(itemKey);
        boolean paid = l.type.equals("RENT");
        int end = startOffset + days - 1;
        long createdMin = Math.max(30, (long) (-startOffset + 2) * D + rnd.nextInt(600));
        if (state.equals("AWAITING_PICKUP")) {
            createdMin = Math.max(40, Math.min(createdMin, D + rnd.nextInt(300)));
        }
        long quote = paid ? rentFor(l, days) : 0;
        long charge = agreed == null ? quote : agreed;

        Neg n = negotiation(itemKey, renter, createdMin + 50);
        msg(n, renter, createdMin + 50, opening);
        msg(n, l.owner, createdMin + 20, paid ? "Sure, it's free on those dates. Send the request with the dates."
                : "Yes, you can borrow it. Send the request for the dates you need.");
        int offerId;
        if (agreed != null && agreed != quote) {
            int first = offer(n, renter, charge, startOffset, end, "Can you do " + charge + " for " + days + " days?", "ACCEPTED",
                    null, createdMin + 10, createdMin);
            offerId = first;
        } else {
            offerId = offer(n, renter, charge, startOffset, end, days + (days == 1 ? " day" : " days") + " please", "ACCEPTED",
                    null, createdMin + 10, createdMin);
        }
        n.status = state.equals("CANCELLED") ? "OPEN" : "AGREED";
        int id = nextRental++;
        String depositStatus = l.deposit > 0 ? "PENDING" : "NONE";
        String status = state;
        Expr picked = null;
        Expr returned = null;
        long lateFee = 0;
        long deduction = 0;
        String reason = null;
        Expr reminder = null;
        Expr overdueNotice = null;
        int pickHour = 9 + rnd.nextInt(9);
        long pickedMin = Math.max(5, (long) -startOffset * D - (pickHour - 6) * H);
        Expr pickedAt = at(startOffset, pickHour, rnd.nextInt(60));
        if (state.equals("ACTIVE") || state.equals("RETURNED")) {
            picked = pickedAt;
            if (l.deposit > 0) {
                depositStatus = "HELD";
            }
        }
        if (state.equals("RETURNED")) {
            int ret = returnOffset == null ? end : returnOffset;
            returned = at(ret, 17 + rnd.nextInt(4), rnd.nextInt(60));
            long late = Math.max(0, ret - end);
            lateFee = late * l.lateFee;
            if (l.deposit > 0) {
                long fromLate = Math.min(lateFee, l.deposit);
                long fromDamage = Math.min(damage, l.deposit - fromLate);
                deduction = fromLate + fromDamage;
                depositStatus = deduction == 0 ? "REFUNDED" : deduction == l.deposit ? "FORFEITED" : "PARTIALLY_REFUNDED";
                List<String> parts = new ArrayList<>();
                if (lateFee > 0) {
                    parts.add("Late return: ₹" + lateFee);
                }
                if (fromDamage > 0) {
                    parts.add("Damage: " + damageReason);
                }
                reason = parts.isEmpty() ? null : String.join("; ", parts);
            }
            reminder = ago((long) -end * D + 9 * H);
            if (late > 0) {
                overdueNotice = ago((long) (-end - 1) * D - 8 * H);
            }
        }
        if (state.equals("ACTIVE")) {
            if (end <= 1) {
                reminder = ago(3 * H);
            }
            if (end < 0) {
                overdueNotice = ago((long) (-end - 1) * D - 8 * H);
            }
        }
        if (state.equals("CANCELLED")) {
            depositStatus = "NONE";
        }
        row("rentals", RENTAL_COLS, id, l.id, uid(renter), n.id, offerId, paid ? "RENT" : "FREE", day(startOffset),
                day(end), money(charge), money(l.deposit), money(l.lateFee), money(lateFee), money(deduction), reason,
                depositStatus, status, picked, returned, cancelledBy == null ? null : uid(cancelledBy), cancelReason,
                reminder, overdueNotice, ago(createdMin));

        // payments
        long payCreated = createdMin - 1;
        boolean settledEarly = "SIMULATED_UPI".equals(payMethod);
        if (paid && charge > 0) {
            String st;
            String method = null;
            switch (state) {
                case "CANCELLED" -> st = settledEarly ? "REFUNDED" : "CANCELLED";
                case "AWAITING_PICKUP" -> st = settledEarly ? "PAID" : "PENDING";
                default -> st = "PAID";
            }
            Object paidWhen = null;
            if (st.equals("PAID") || st.equals("REFUNDED")) {
                method = settledEarly ? "SIMULATED_UPI" : "CASH";
                paidWhen = settledEarly ? (Object) (payCreated - 30) : pickedAt;
            }
            payment(id, null, renter, l.owner, "RENTAL_FEE", charge, method, st, payCreated, paidWhen);
        }
        if (l.deposit > 0) {
            String st = state.equals("CANCELLED") ? "CANCELLED" : state.equals("AWAITING_PICKUP") ? "PENDING" : "PAID";
            payment(id, null, renter, l.owner, "SECURITY_DEPOSIT", l.deposit, st.equals("PAID") ? "CASH" : null, st, payCreated,
                    st.equals("PAID") ? pickedAt : null);
        }
        long returnMin = 0;
        if (state.equals("RETURNED")) {
            int ret = returnOffset == null ? end : returnOffset;
            returnMin = Math.max(10, (long) -ret * D - 30 * H);
            if (l.deposit > 0) {
                long fromLate = Math.min(lateFee, l.deposit);
                long fromDamage = deduction - fromLate;
                Expr settleAt = plus(returned, 75);
                if (fromLate > 0) {
                    payment(id, null, renter, l.owner, "LATE_FEE", fromLate, "DEPOSIT_ADJUSTMENT", "PAID", settleAt, settleAt);
                }
                if (fromDamage > 0) {
                    payment(id, null, renter, l.owner, "DAMAGE_CHARGE", fromDamage, "DEPOSIT_ADJUSTMENT", "PAID", settleAt, settleAt);
                }
                if (l.deposit - deduction > 0) {
                    payment(id, null, l.owner, renter, "DEPOSIT_REFUND", l.deposit - deduction, "SIMULATED_UPI", "PAID", settleAt,
                            settleAt);
                }
            } else if (lateFee > 0) {
                payment(id, null, renter, l.owner, "LATE_FEE", lateFee, "CASH", "PAID", returned, returned);
            }
        }

        // QR codes
        switch (state) {
            case "AWAITING_PICKUP" -> qr(id, null, "PICKUP", "PENDING", createdMin, null, null);
            case "CANCELLED" -> qr(id, null, "PICKUP", "REVOKED", createdMin, null, null);
            case "ACTIVE" -> {
                qr(id, null, "PICKUP", "VERIFIED", createdMin, pickedAt, l.owner);
                qr(id, null, "RETURN", "PENDING", pickedAt, null, null);
            }
            default -> {
                qr(id, null, "PICKUP", "VERIFIED", createdMin, pickedAt, l.owner);
                qr(id, null, "RETURN", "VERIFIED", pickedAt, returned, l.owner);
            }
        }

        // notifications for the main moments
        notify(renter, "OFFER_ACCEPTED", "Offer accepted", name(l.owner) + " accepted your request for " + l.title + ".",
                null, null, id, null, null, createdMin, true);
        if (state.equals("ACTIVE") || state.equals("RETURNED")) {
            notify(renter, "PICKUP_CONFIRMED", "Pickup confirmed", "You picked up " + l.title + ".", null, null, id, null, null,
                    pickedMin, state.equals("RETURNED") || pickedMin > 2 * D);
        }
        if (state.equals("RETURNED")) {
            notify(renter, "RETURN_CONFIRMED", "Return confirmed", name(l.owner) + " confirmed the return of " + l.title + ".",
                    null, null, id, null, null, returnMin, returnMin > 2 * D);
            if (renterRating > 0) {
                review(id, null, renter, l.owner, "LENDER", renterRating, renterComment, Math.max(5, returnMin - 5 * H));
            }
            if (ownerRating > 0) {
                review(id, null, l.owner, renter, "BORROWER", ownerRating, ownerComment, Math.max(4, returnMin - 7 * H));
            }
        }
        if (state.equals("CANCELLED")) {
            String other = renter.equals(cancelledBy) ? l.owner : renter;
            notify(other, "BOOKING_CANCELLED", "Booking cancelled", name(cancelledBy) + " cancelled the booking of " + l.title
                    + ". Reason: " + cancelReason, null, null, id, null, null, Math.max(5, createdMin - 6 * H), true);
        }
        return id;
    }

    private static final String SALE_COLS = "id, listing_id, buyer_id, negotiation_id, offer_id, listed_price, agreed_price, "
            + "status, handed_over_at, cancelled_by, cancel_reason, created_at";

    /** A sale whose offer chain is already in place; creates the sale, payment, QR code and reviews. */
    private int sale(Neg n, int acceptedOffer, long agreed, String state, long createdMin, Long handedMin, String payMethod,
                     String cancelledBy, String cancelReason, int buyerRating, int sellerRating, String buyerComment,
                     String sellerComment) {
        Listing l = n.item;
        int id = nextSale++;
        row("sales", SALE_COLS, id, l.id, uid(n.buyer), n.id, acceptedOffer, money(l.salePrice), money(agreed), state,
                handedMin == null ? null : ago(handedMin), cancelledBy == null ? null : uid(cancelledBy), cancelReason, ago(createdMin));
        n.status = state.equals("CANCELLED") ? "OPEN" : "AGREED";
        switch (state) {
            case "COMPLETED" -> {
                boolean upi = "SIMULATED_UPI".equals(payMethod);
                payment(null, id, n.buyer, l.owner, "SALE_PRICE", agreed, upi ? "SIMULATED_UPI" : "CASH", "PAID", createdMin - 1,
                        upi ? createdMin - 40 : handedMin);
                qr(null, id, "HANDOFF", "VERIFIED", createdMin, handedMin, l.owner);
                l.status = "SOLD";
                l.updatedMin = handedMin;
                notify(n.buyer, "SALE_COMPLETED", "Purchase complete", "You received " + l.title + ".", null, null, null, id, null,
                        handedMin, true);
                if (buyerRating > 0) {
                    review(null, id, n.buyer, l.owner, "SELLER", buyerRating, buyerComment, Math.max(3, handedMin - 4 * H));
                }
                if (sellerRating > 0) {
                    review(null, id, l.owner, n.buyer, "BUYER", sellerRating, sellerComment, Math.max(3, handedMin - 6 * H));
                }
            }
            case "AWAITING_HANDOFF" -> {
                boolean upi = "SIMULATED_UPI".equals(payMethod);
                payment(null, id, n.buyer, l.owner, "SALE_PRICE", agreed, upi ? "SIMULATED_UPI" : null, upi ? "PAID" : "PENDING",
                        createdMin - 1, upi ? createdMin - 30 : null);
                qr(null, id, "HANDOFF", "PENDING", createdMin, null, null);
                l.status = "RESERVED";
            }
            default -> {
                payment(null, id, n.buyer, l.owner, "SALE_PRICE", agreed, null, "CANCELLED", createdMin - 1, null);
                qr(null, id, "HANDOFF", "REVOKED", createdMin, null, null);
                String other = n.buyer.equals(cancelledBy) ? l.owner : n.buyer;
                notify(other, "BOOKING_CANCELLED", "Sale cancelled", name(cancelledBy) + " cancelled the sale of " + l.title
                        + ". Reason: " + cancelReason, null, null, null, id, null, Math.max(5, createdMin - 5 * H), true);
            }
        }
        notify(n.buyer, "OFFER_ACCEPTED", "Offer accepted", name(l.owner) + " accepted ₹" + agreed + " for " + l.title + ".",
                null, null, null, id, null, createdMin, true);
        return id;
    }

    /** Simple sale at (or near) the listed price with a short chat. */
    private int quickSale(String itemKey, String buyer, long agreed, int daysAgo, String payMethod, int buyerRating,
                          int sellerRating, String buyerComment, String sellerComment) {
        Listing l = item(itemKey);
        long created = daysAgo * D + rnd.nextInt(300);
        Neg n = negotiation(itemKey, buyer, created + 6 * H);
        msg(n, buyer, created + 6 * H, "Hi! Is the " + l.title.toLowerCase() + " still available?");
        msg(n, l.owner, created + 5 * H, "Yes, it is.");
        int o;
        if (agreed < l.salePrice) {
            int first = offer(n, buyer, agreed, null, null, "Would you take ₹" + agreed + "?", "ACCEPTED", null, created + 4 * H, created);
            o = first;
        } else {
            o = offer(n, buyer, agreed, null, null, "I'll take it at the listed price.", "ACCEPTED", null, created + 4 * H, created);
        }
        long handed = Math.max(60, created - (6 + rnd.nextInt(30)) * H);
        return sale(n, o, agreed, "COMPLETED", created, handed, payMethod, null, null, buyerRating, sellerRating, buyerComment,
                sellerComment);
    }

    private void stories() {
        // 1. The bargaining example from the brief: listed at ₹1,500, offer ₹1,000, counter ₹1,250, accepted.
        Neg casio = negotiation("casio", "priya", 9 * D);
        msg(casio, "priya", 9 * D, "Hi Aarav, is the FX-991EX still available? Does it come with the cover?");
        msg(casio, "aarav", 9 * D - 40, "Yes, both. It's almost new.");
        int o1 = offer(casio, "priya", 1000, null, null, "Can you do ₹1,000? I'm a second year on a budget.", "COUNTERED", null,
                9 * D - 70, 8 * D - 300);
        int o2 = offer(casio, "aarav", 1250, null, null, "Meet halfway at ₹1,250?", "ACCEPTED", o1, 8 * D - 300, 8 * D - 420);
        msg(casio, "priya", 8 * D - 430, "Deal! I'll pay on UPI and pick it up after class.");
        notify("aarav", "OFFER_RECEIVED", "New offer", "Priya Patel offered ₹1,000 for Casio FX-991EX scientific calculator.",
                null, casio.id, null, null, null, 9 * D - 70, true);
        notify("priya", "OFFER_COUNTERED", "Counter-offer received", "Aarav Sharma countered: ₹1,250 for Casio FX-991EX "
                + "scientific calculator.", null, casio.id, null, null, null, 8 * D - 300, true);
        sale(casio, o2, 1250, "COMPLETED", 8 * D - 420, 7 * D - 200, "SIMULATED_UPI", null, null, 5, 5,
                "Calculator exactly as described, Aarav was on time. Fair bargain.", "Quick payment and friendly. Recommended buyer.");

        // 2. Completed sales
        quickSale("clrs", "aryan", 900, 20, "CASH", 5, 5, "Book in great shape.", "Smooth deal.");
        quickSale("drafter", "navya", 350, 25, "CASH", 4, 5, "Works fine, one screw was loose.", "Polite buyer.");
        quickSale("mattress", "kavya", 1300, 10, "CASH", 4, 5, "Comfortable, as described.", "Picked up on time.");
        quickSale("letusc", "om", 200, 15, "SIMULATED_UPI", 5, 0, "Thanks!", null);
        quickSale("grewal", "pooja", 400, 18, "CASH", 4, 4, "Good copy.", "Thanks Pooja.");
        quickSale("fan", "arjun", 800, 30, "CASH", 5, 5, "Fan works well.", "Great buyer.");
        quickSale("hcverma", "myra", 550, 12, "SIMULATED_UPI", 5, 5, "Both volumes clean!", "Paid instantly.");
        quickSale("headset", "ishaan", 750, 21, "CASH", 4, 4, "Works.", "OK buyer.");
        int beanbag = quickSale("beanbag", "saanvi", 1100, 3, "CASH", 0, 0, null, null);
        notify("saanvi", "SALE_COMPLETED", "Leave a review", "How was buying the XL bean bag from Tara Bose? Leave a review.",
                null, null, null, beanbag, null, 2 * D, false);

        // Dhruv's purchase that ends in a payment dispute
        int dhruvSale = quickSale("labmanuals", "dhruv", 300, 8, "CASH", 0, 0, null, null);

        // 3. Reserved sale awaiting the QR handoff (Rohan buying Vihaan's monitor)
        Neg monitor = negotiation("monitor", "rohan", 2 * D);
        msg(monitor, "rohan", 2 * D, "Hey Vihaan, any dead pixels on the monitor?");
        msg(monitor, "vihaan", 2 * D - 30, "None, I can show you before you pay.");
        int mo1 = offer(monitor, "rohan", 5800, null, null, "₹5,800?", "COUNTERED", null, 2 * D - 60, D + 20 * H);
        int mo2 = offer(monitor, "vihaan", 6000, null, null, "₹6,000 final, cables included.", "ACCEPTED", mo1, D + 20 * H, D + 18 * H);
        msg(monitor, "rohan", D + 17 * H, "Done. I'll pay cash when I pick it up tomorrow evening.");
        sale(monitor, mo2, 6000, "AWAITING_HANDOFF", D + 18 * H, null, null, null, null, 0, 0, null, null);
        notify("vihaan", "OFFER_ACCEPTED", "Offer accepted", "Rohan Gupta accepted ₹6,000 for Dell 24-inch IPS monitor. "
                + "Meet him and scan his QR code at the handoff.", null, monitor.id, null, null, null, D + 18 * H, false);

        // 4. Cancelled sale (Ishaan backs out after agreeing)
        Neg dumb = negotiation("dumbbells", "ishaan", 11 * D);
        int db1 = offer(dumb, "ishaan", 1100, null, null, null, "ACCEPTED", null, 11 * D, 11 * D - 90);
        sale(dumb, db1, 1100, "CANCELLED", 11 * D - 90, null, null, "ishaan", "Found a cheaper set elsewhere", 0, 0, null, null);

        // 5. Rentals and loans that were returned
        rental("drill", "aditya", -20, 3, null, "RETURNED", null, 0, null, null, null, "CASH", 5, 5,
                "Drill worked perfectly and both batteries were charged.", "Returned clean and on time.",
                "Hi, I need the drill for our CE project model this weekend.");
        rental("drill", "krish", -9, 2, 280L, "RETURNED", null, 0, null, null, null, "SIMULATED_UPI", 4, 5,
                "Good drill, bits were a bit worn.", "Careful renter.", "Can I rent the drill for 2 days?");
        rental("tent", "kabir", -30, 7, null, "RETURNED", -23, 0, null, null, null, "CASH", 4, 4,
                "Tent was great for the trek. Brought it back a day late, sorry!", "Returned a day late but in good shape.",
                "Planning a trek with friends, is the tent free next week?");
        rental("guitar", "aanya", -40, 5, null, "RETURNED", null, 0, null, null, null, "CASH", 5, 5,
                "Lovely guitar, strings were fresh.", "Took good care of it.", "Can I rent the guitar for the cultural fest practice?");
        rental("dslr", "diya", -15, 3, 1300L, "RETURNED", null, 0, null, null, null, "SIMULATED_UPI", 5, 5,
                "Camera and batteries were perfect for our fest coverage.", "Responsible renter, returned on time.",
                "Need the DSLR for the fest coverage, 3 days.");
        int damagedRental = rental("dslr", "dhruv", -27, 2, null, "RETURNED", -26, 1500,
                "Lens cap missing and a deep scratch on the LCD screen", null, null, "CASH", 2, 1,
                "Owner kept part of my deposit.", "Camera came back scratched and the lens cap was missing.",
                "Need a camera for a project video.");
        rental("jbl", "ishaan", -12, 2, null, "RETURNED", null, 0, null, null, null, "CASH", 4, 3,
                "Good speaker.", "Returned on time, but replies were rude.", "Need the speaker for a hostel party on Saturday.");
        rental("multimeter", "navya", -18, 4, null, "RETURNED", null, 0, null, null, null, "SIMULATED_UPI", 5, 5,
                "Accurate and the probes are fine.", "Thanks Navya!", "Can I rent the multimeter for my lab assignment?");
        rental("blazer", "kunal", -35, 2, null, "RETURNED", null, 0, null, null, null, "CASH", 5, 5,
                "Fit perfectly for my interview - got the internship!", "Returned dry-cleaned. Excellent.",
                "I have placement interviews on Monday and Tuesday. Is the blazer available?");
        rental("firefox", "myra", -22, 7, null, "RETURNED", null, 0, null, null, null, "CASH", 4, 5,
                "Cycle was handy, brakes need some tightening.", "Good renter.", "Can I rent the cycle for a week?");
        rental("backpack", "vivaan", -45, 5, null, "RETURNED", null, 0, null, null, null, "CASH", 5, 5,
                "Perfect for the Triund trek.", "Thanks Vivaan!", "Need the backpack for a 5-day trek.");
        rental("firefox", "nikhil", -50, 3, null, "RETURNED", -46, 0, null, null, null, "CASH", 3, 2,
                "Okay cycle.", "Returned two days late without replying to messages.", "Need a cycle for 3 days.");
        rental("jbl", "nikhil", -32, 2, null, "RETURNED", -28, 0, null, null, null, "CASH", 3, 2,
                "Fine.", "Three days late. Had to chase him for it.", "Speaker for the weekend?");
        rental("mano", "kavya", -28, 10, null, "RETURNED", null, 0, null, null, null, null, 5, 5,
                "Thank you so much Diya!", "Returned on time and clean.", "Could I borrow Mano for the digital design course?");
        rental("umbrella", "saanvi", -16, 2, null, "RETURNED", null, 0, null, null, null, null, 5, 5,
                "Saved me in the rain!", "Thanks!", "It's pouring, could I borrow the umbrella for two days?");
        rental("screwdrivers", "pooja", -13, 2, null, "RETURNED", null, 0, null, null, null, null, 5, 4,
                "Exactly what I needed.", "All bits returned.", "Need the screwdriver set to fix my laptop hinge.");
        rental("chess", "atharv", -19, 3, null, "RETURNED", null, 0, null, null, null, null, 5, 5,
                "Great set for the club meet.", "Thanks Atharv.", "Can I borrow the chess set for the club tournament?");
        rental("tape", "aditya", -24, 2, null, "RETURNED", null, 0, null, null, null, null, 4, 5,
                "Works.", "Returned quickly.", "Borrowing the tape for a site measurement.");
        rental("dsanotes", "kavya", -18, 7, null, "RETURNED", null, 0, null, null, null, null, 5, 5,
                "Notes are super clear, helped me a lot in the mid-sems.", "Returned on time, thanks!",
                "Could I borrow your DSA notes before the mid-sem exams?");
        rental("dsanotes", "jasleen", -9, 4, null, "RETURNED", null, 0, null, null, null, null, 5, 5,
                "Very well organised notes.", "Careful with the pages. Thanks!", "Can I borrow the notes for a few days?");
        rental("arduino", "aryan", -12, 3, null, "RETURNED", null, 0, null, null, null, "SIMULATED_UPI", 5, 5,
                "Kit was complete and well organised.", "All parts returned, great renter.",
                "Need the Arduino kit for a hackathon this weekend.");
        rental("microscope", "zoya", -17, 3, null, "RETURNED", null, 0, null, null, null, null, 5, 5,
                "Great for the field trip samples!", "Careful with equipment.", "Can I borrow the microscope for a field trip?");

        // Rating ring: three tiny deals each way, all five stars, within a few weeks
        for (int i = 0; i < 3; i++) {
            rental("controller", "mohit", -26 + i * 7, 1, null, "RETURNED", null, 0, null, null, null, "CASH", 5, 5,
                    "Best owner ever!!", "Best renter ever!!", "Controller for tonight?");
            rental("fx82", "yash", -25 + i * 7, 1, null, "RETURNED", null, 0, null, null, null, null, 5, 5,
                    "Super helpful, 10/10!!", "Perfect borrower 10/10!!", "Calculator for tomorrow's quiz?");
        }

        // Serial cancellations: agreed bookings that Ishaan cancelled before pickup
        rental("badminton", "ishaan", 3, 2, null, "CANCELLED", null, 0, null, "ishaan", "Plans changed", null, 0, 0, null, null,
                "Racquets for the weekend?");
        rental("projector", "ishaan", 5, 1, null, "CANCELLED", null, 0, null, "ishaan", "Not needed anymore", null, 0, 0, null, null,
                "Projector for a movie night?");
        rental("arduino", "ishaan", 4, 3, null, "CANCELLED", null, 0, null, "ishaan", "Got one from a friend", null, 0, 0, null, null,
                "Need the Arduino kit for a mini project.");

        // 6. Items currently out (one of them overdue)
        int overdue = rental("guitar", "nikhil", -8, 3, null, "ACTIVE", null, 0, null, null, null, "CASH", 0, 0, null, null,
                "Can I rent the guitar for a performance on Friday?");
        notify("nikhil", "OVERDUE", "Return overdue", "Yamaha F310 acoustic guitar was due 6 days ago. Please return it to Kabir Singh "
                + "as soon as possible.", null, null, overdue, null, null, 5 * D + 8 * H, false);
        notify("kabir", "OVERDUE", "Your item is overdue", "Nikhil Bansal has not yet returned Yamaha F310 acoustic guitar.",
                null, null, overdue, null, null, 5 * D + 8 * H, true);
        rental("dslr", "shreya", -1, 3, null, "ACTIVE", null, 0, null, null, null, "SIMULATED_UPI", 0, 0, null, null,
                "DSLR for my sister's convocation shoot?");
        int tentNow = rental("tent", "rohan", -2, 5, null, "ACTIVE", null, 0, null, null, null, "SIMULATED_UPI", 0, 0, null, null,
                "Need the tent for a weekend camp near the hills.");
        notify("aarav", "PAYMENT_RECEIVED", "Payment received (simulated)", "Rohan Gupta paid ₹600 (rental fee) for 3-person "
                + "camping tent.", null, null, tentNow, null, null, 2 * D + 5 * H, true);
        rental("drill", "harsh", 0, 2, null, "ACTIVE", null, 0, null, null, null, "CASH", 0, 0, null, null,
                "Drill for fixing shelves in the common room?");
        rental("rpi", "atharv", -3, 7, 650L, "ACTIVE", null, 0, null, null, null, "SIMULATED_UPI", 0, 0, null, null,
                "Pi for an IoT hackathon this week.");
        rental("powerbank", "ananya", -1, 3, null, "ACTIVE", null, 0, null, null, null, null, 0, 0, null, null,
                "Could I borrow the power bank for a trip home?");
        rental("soldering", "aditi", -2, 3, null, "ACTIVE", null, 0, null, null, null, "CASH", 0, 0, null, null,
                "Soldering kit for my minor project PCB.");

        // 7. Agreed and waiting for pickup (QR demo: Priya picks up Aarav's Arduino kit today)
        int pickup = rental("arduino", "priya", 0, 3, null, "AWAITING_PICKUP", null, 0, null, null, null, "SIMULATED_UPI", 0, 0,
                null, null, "Hi! Can I rent the Arduino kit for our embedded lab project?");
        notify("aarav", "PAYMENT_RECEIVED", "Payment received (simulated)", "Priya Patel paid ₹180 (rental fee) for Arduino Uno "
                + "starter kit. The deposit will be collected at pickup.", null, null, pickup, null, null, 50, false);
        notify("priya", "OFFER_ACCEPTED", "Booking confirmed", "Aarav Sharma accepted your request for Arduino Uno starter kit. "
                + "Show your pickup QR code when you meet.", null, null, pickup, null, null, 55, false);
        rental("projector", "kunal", 1, 1, null, "AWAITING_PICKUP", null, 0, null, null, null, null, 0, 0, null, null,
                "Projector for our case competition presentation tomorrow?");
        rental("chess", "om", 2, 2, null, "AWAITING_PICKUP", null, 0, null, null, null, null, 0, 0, null, null,
                "Can I borrow the chess set this weekend?");

        // 8. Open negotiations that demo users can act on
        Neg breadboard = negotiation("breadboard", "kavya", 5 * H);
        msg(breadboard, "kavya", 5 * H, "Hi Aarav! Is the breadboard kit available? I need it for the circuits lab.");
        offer(breadboard, "kavya", 250, null, null, "Would ₹250 work?", "PENDING", null, 4 * H, null);
        notify("aarav", "OFFER_RECEIVED", "New offer", "Kavya Nair offered ₹250 for Breadboard + 65 jumper wires kit.", null,
                breadboard.id, null, null, null, 4 * H, false);

        Neg headphones = negotiation("headphones", "aarav", 30 * H);
        msg(headphones, "aarav", 30 * H, "Are the XM4s still under warranty?");
        msg(headphones, "vihaan", 29 * H, "Two more months of warranty, bill included.");
        int h1 = offer(headphones, "aarav", 12000, null, null, "₹12,000?", "COUNTERED", null, 28 * H, 6 * H);
        offer(headphones, "vihaan", 13500, null, null, "Can do ₹13,500 with the bill and case.", "PENDING", h1, 6 * H, null);
        notify("aarav", "OFFER_COUNTERED", "Counter-offer received", "Vihaan Chopra countered: ₹13,500 for Sony WH-1000XM4 "
                + "noise-cancelling headphones.", null, headphones.id, null, null, null, 6 * H, false);

        Neg laptopV = negotiation("laptop", "vivaan", 3 * D);
        msg(laptopV, "vivaan", 3 * D, "Interested in the IdeaPad. Any issues with the battery?");
        msg(laptopV, "parth", 3 * D - 60, "Battery is at 86%, lasts around 5 hours.");
        int l1 = offer(laptopV, "vivaan", 24000, null, null, "₹24,000?", "COUNTERED", null, 3 * D - 90, 20 * H);
        offer(laptopV, "parth", 26500, null, null, "₹26,500 is the lowest I can go.", "PENDING", l1, 20 * H, null);
        Neg laptopR = negotiation("laptop", "rohan", 26 * H);
        offer(laptopR, "rohan", 25000, null, null, "Can pay ₹25,000 cash today.", "PENDING", null, 26 * H, null);

        Neg fridge = negotiation("fridge", "priya", 20 * H);
        msg(fridge, "priya", 20 * H, "Hi Manav, is the fridge allowed in Hostel E rooms?");
        msg(fridge, "manav", 19 * H, "Small ones are fine as far as I know, but please check with your warden.");
        offer(fridge, "priya", 4500, null, null, "Would you take ₹4,500?", "PENDING", null, 18 * H, null);
        Neg fridgeIra = negotiation("fridge", "ira", 4 * D);
        offer(fridgeIra, "ira", 4000, null, null, null, "REJECTED", null, 4 * D, 3 * D);
        msg(fridgeIra, "manav", 3 * D - 5, "Sorry, ₹4,000 is too low.");

        Neg cycle = negotiation("cycle", "shreya", 5 * D);
        msg(cycle, "shreya", 5 * D, "Hi! Are the gears smooth?");
        offer(cycle, "shreya", 3500, null, null, null, "EXPIRED", null, 5 * D - 30, 3 * D - 30);
        msg(cycle, "shreya", 2 * D, "Hey, my offer expired - are you still selling?");

        Neg speaker = negotiation("jbl", "priya", 7 * H);
        msg(speaker, "priya", 7 * H, "Can I rent the JBL for 3 days next weekend? Society event.");
        offer(speaker, "priya", 300, 6, 8, "₹300 for 3 days?", "PENDING", null, 6 * H, null);
        notify("kabir", "OFFER_RECEIVED", "New offer", "Priya Patel proposed ₹300 to rent JBL Flip 5 Bluetooth speaker.",
                null, speaker.id, null, null, null, 6 * H, false);

        Neg keys = negotiation("casiokeys", "om", 6 * D);
        offer(keys, "om", 6800, null, null, null, "WITHDRAWN", null, 6 * D, 6 * D - 120);
        Neg keys2 = negotiation("casiokeys", "kunal", 4 * D);
        offer(keys2, "kunal", 4800, null, null, null, "REJECTED", null, 4 * D, 4 * D - 200);
        msg(keys2, "myra", 4 * D - 205, "Too low, sorry. It's barely used.");

        Neg notes = negotiation("dsanotes", "saanvi", 9 * H);
        msg(notes, "saanvi", 9 * H, "Hi Aarav, do the DSA notes cover graphs and DP? I'm in 2nd year.");
        msg(notes, "aarav", 8 * H, "Yes, both with solved questions. Send a borrow request for the dates you need.");

        Neg harassment = negotiation("kurta", "ishaan", 14 * D);
        msg(harassment, "ishaan", 14 * D, "Is the kurta available for the fest?");
        msg(harassment, "aanya", 14 * D - 30, "Yes, it's a women's set though.");
        msg(harassment, "ishaan", 14 * D - 60, "Whatever. Give me your number instead.");
        msg(harassment, "ishaan", 14 * D - 65, "Reply fast, I'm waiting.");
        harassment.status = "CLOSED";

        Neg iphone = negotiation("iphone", "priya", 5 * D);
        msg(iphone, "priya", 5 * D, "Can I see the phone before paying?");
        msg(iphone, "vikram", 5 * D - 20, "No meetups, pay ₹5,000 advance on UPI first and I'll deliver.");
        msg(iphone, "priya", 5 * D - 40, "That sounds unsafe. I'll pass.");

        // Item availability blocks
        row("availability_blocks", "listing_id, start_date, end_date, reason", item("tent").id, day(20), day(25), "Family trip");
        row("availability_blocks", "listing_id, start_date, end_date, reason", item("dslr").id, day(10), day(14), "Exam week");

        // remember ids needed by the Trust & Safety section
        storyIds.put("damagedRental", damagedRental);
        storyIds.put("dhruvSale", dhruvSale);
        storyIds.put("overdue", overdue);
        storyIds.put("harassmentNeg", harassment.id);
        storyIds.put("iphoneNeg", iphone.id);
    }

    private final Map<String, Integer> storyIds = new HashMap<>();

    private void browsing() {
        // Views over the last two weeks, weighted towards a few popular listings
        String[] popular = {"laptop", "fridge", "headphones", "dslr", "monitor", "casiokeys", "drone", "cycle", "arduino", "jbl"};
        List<String> students = new ArrayList<>();
        for (String[] p : PEOPLE) {
            if (!p[0].equals("karan") && !p[0].equals("riya") && !p[0].equals("arnav") && !p[0].equals("mehul")) {
                students.add(p[0]);
            }
        }
        List<Listing> live = new ArrayList<>();
        for (Listing l : items.values()) {
            if (l.status.equals("AVAILABLE") || l.status.equals("RESERVED")) {
                live.add(l);
            }
        }
        for (int i = 0; i < 520; i++) {
            Listing l = i % 3 == 0 ? item(popular[rnd.nextInt(popular.length)]) : live.get(rnd.nextInt(live.size()));
            String viewer = students.get(rnd.nextInt(students.size()));
            if (viewer.equals(l.owner)) {
                continue;
            }
            long min = Math.min(l.createdMin - 10, rnd.nextInt(14 * (int) D));
            row("listing_views", "user_id, listing_id, viewed_at", uid(viewer), l.id, ago(Math.max(5, min)));
        }
        java.util.Set<String> saved = new java.util.HashSet<>();
        for (int i = 0; i < 90; i++) {
            Listing l = i % 2 == 0 ? item(popular[rnd.nextInt(popular.length)]) : live.get(rnd.nextInt(live.size()));
            String who = students.get(rnd.nextInt(students.size()));
            if (who.equals(l.owner) || !saved.add(who + ":" + l.id)) {
                continue;
            }
            row("wishlist_items", "user_id, listing_id, created_at", uid(who), l.id, ago(Math.max(10, rnd.nextInt(12 * (int) D))));
        }
        for (String k : new String[]{"laptop", "headphones", "dslr"}) {
            if (saved.add("aarav:" + item(k).id) && !item(k).owner.equals("aarav")) {
                row("wishlist_items", "user_id, listing_id, created_at", uid("aarav"), item(k).id, ago(2 * D));
            }
            if (saved.add("priya:" + item(k).id)) {
                row("wishlist_items", "user_id, listing_id, created_at", uid("priya"), item(k).id, ago(3 * D));
            }
        }
        notify("priya", "PRICE_DROP", "Price drop on a saved item", "Canon EOS 1500D DSLR with 18-55mm lens is now ₹450/day "
                + "(was ₹500/day).", item("dslr").id, null, null, null, null, 2 * D, false);
    }

    // ---- Trust & Safety ----------------------------------------------------------------------------------

    private static final String COMPLAINT_COLS = "id, complainant_id, reported_user_id, listing_id, rental_id, sale_id, "
            + "negotiation_id, category, description, status, priority, outcome, resolution_notes, assigned_admin_id, created_at, "
            + "updated_at, resolved_at";

    private int complaint(String complainant, String reported, String itemKey, Integer rental, Integer sale, Integer negotiation,
                          String category, String priority, String description, String status, String outcome, String notes,
                          String admin, long createdMin, Long resolvedMin) {
        int id = nextComplaint++;
        long updated = resolvedMin != null ? resolvedMin : Math.max(10, createdMin - 6 * H);
        row("complaints", COMPLAINT_COLS, id, uid(complainant), uid(reported), itemKey == null ? null : item(itemKey).id, rental,
                sale, negotiation, category, description, status, priority, outcome, notes, admin == null ? null : uid(admin),
                ago(createdMin), ago(updated), resolvedMin == null ? null : ago(resolvedMin));
        notify(complainant, "COMPLAINT_UPDATE", "Report received", "We received your report (" + String.format("CASE-%04d", id)
                + "). An admin will review it.", null, null, null, null, id, createdMin, true);
        return id;
    }

    private void evidence(int complaint, String by, String file, String statement, long min) {
        row("complaint_evidence", "complaint_id, uploaded_by, file_path, statement, created_at", complaint, uid(by),
                file == null ? null : "res:images/evidence/" + file + ".svg", statement, ago(min));
    }

    private void audit(int admin, String target, String itemKey, Integer complaint, String action, String reason, String details,
                       long min) {
        row("admin_actions", "admin_id, target_user_id, listing_id, complaint_id, action, reason, details, created_at", admin,
                target == null ? null : uid(target), itemKey == null ? null : item(itemKey).id, complaint, action, reason, details,
                ago(min));
    }

    private void trustAndSafety() {
        audit(1, "aarav", null, null, "MARK_TRUSTED", "Verified student with consistently positive reviews, on-time handoffs and no complaints",
                null, 6 * D);
        audit(1, "priya", null, null, "MARK_TRUSTED", "Verified student, reliable payments and on-time returns", null, 5 * D);

        // Karan: fake listings -> confirmed violation -> suspended (full audit trail)
        int c6 = complaint("kavya", "karan", "oneplus", null, null, null, "FRAUDULENT_ACCOUNT", "HIGH",
                "This account asked me to pay ₹2,000 advance on UPI for the OnePlus phone, then stopped replying and blocked me.",
                "RESOLVED", "UPHELD", "Advance-payment scam confirmed from chat screenshots and a second report. Account suspended.",
                "safety", 22 * D, 17 * D);
        evidence(c6, "kavya", "chat-screenshot", "Screenshot of the chat where he asks for advance payment.", 22 * D - 10);
        int c7 = complaint("meera", "karan", "macbook", null, null, null, "FAKE_LISTING", "HIGH",
                "The MacBook photos are copied from an online store listing (same watermark). Seller refuses to meet.",
                "RESOLVED", "UPHELD", "Photos traced to an online store; listing removed.", "safety", 21 * D, 18 * D);
        evidence(c7, "meera", "listing-screenshot", "Reverse image search result showing the same photo on a store website.", 21 * D - 15);
        audit(2, "karan", null, c6, "START_CASE_REVIEW", "Case picked up for review", null, 21 * D + 600);
        audit(2, "karan", null, null, "FLAG_ACCOUNT", "Advance-payment request reported by a student", null, 21 * D + 500);
        audit(2, "karan", null, null, "OPEN_INVESTIGATION", "Second independent report (CASE-0007) about a fake listing", null, 20 * D);
        audit(2, "karan", null, c7, "START_CASE_REVIEW", "Case picked up for review", null, 20 * D - 10);
        audit(2, "karan", "macbook", null, "REMOVE_LISTING", item("macbook").removedReason, "MacBook Air M1 - urgent sale", 18 * D + 30);
        audit(2, "karan", "oneplus", null, "REMOVE_LISTING", item("oneplus").removedReason, "OnePlus Nord CE (new, unopened)", 18 * D + 20);
        audit(2, "karan", null, c7, "RESOLVE_COMPLAINT", "Photos traced to an online store; listing removed.", "Complaint upheld", 18 * D);
        audit(2, "karan", null, null, "CONFIRM_VIOLATION", "Advance-payment scam confirmed by two independent reports and chat evidence",
                null, 17 * D + 30);
        audit(2, "karan", null, null, "SUSPEND", "Fraud confirmed: fake listings and advance-payment requests (CASE-0006, CASE-0007)",
                null, 17 * D + 10);
        audit(2, "karan", null, c6, "RESOLVE_COMPLAINT", "Advance-payment scam confirmed from chat screenshots and a second report. "
                + "Account suspended.", "Complaint upheld", 17 * D);
        notify("karan", "LISTING_REMOVED", "Listing removed", "“MacBook Air M1 - urgent sale” was removed by the LendLoop team.",
                item("macbook").id, null, null, null, null, 18 * D + 30, true);
        notify("karan", "ACCOUNT", "Account suspended", "Your account was suspended by the LendLoop team. Reason: Fraud confirmed.",
                null, null, null, null, null, 17 * D + 10, false);

        // Dhruv: damage dispute (upheld) and a payment dispute awaiting information
        int c4 = complaint("atharv", "dhruv", "dslr", storyIds.get("damagedRental"), null, null, "DAMAGED_ITEM", "MEDIUM",
                "The DSLR came back with a deep scratch on the LCD and the lens cap was missing. I deducted ₹1,500 from the deposit.",
                "RESOLVED", "UPHELD", "Pickup and return photos show the scratch is new. The deduction stands.", "safety", 25 * D, 23 * D);
        evidence(c4, "atharv", "damaged-lens", "Photo of the scratched screen taken at the return.", 25 * D - 20);
        evidence(c4, "dhruv", null, "The scratch was small and the cap was loose when I picked it up.", 24 * D);
        audit(2, "dhruv", null, c4, "START_CASE_REVIEW", "Case picked up for review", null, 24 * D + 300);
        audit(2, "dhruv", null, c4, "REQUEST_INFO", "Please share any photos you took at pickup.", null, 24 * D + 200);
        audit(2, "dhruv", null, c4, "RESOLVE_COMPLAINT", "Pickup and return photos show the scratch is new. The deduction stands.",
                "Complaint upheld; deposit deduction confirmed", 23 * D);
        int dhruvSale = storyIds.get("dhruvSale");
        int c5 = complaint("sneha", "dhruv", "labmanuals", null, dhruvSale, null, "PAYMENT_DISPUTE", "HIGH",
                "Dhruv paid only ₹100 in cash instead of the agreed ₹300 and the handoff was recorded as fully paid.",
                "AWAITING_INFO", null, null, "safety", 6 * D, null);
        disputedSale = dhruvSale;
        audit(2, "dhruv", null, c5, "START_CASE_REVIEW", "Case picked up for review", null, 5 * D);
        audit(2, "dhruv", null, c5, "REQUEST_INFO", "Both students: please describe the cash handoff and share any chat messages "
                + "about the amount.", null, 4 * D);
        notify("dhruv", "COMPLAINT_UPDATE", "Your side of the story", "A report involving you (CASE-0005) is being reviewed. Please "
                + "describe the cash handoff. You can add a statement from this notification.", null, null, null, null, c5, 4 * D, false);

        // Vikram: copied listings and a suspicious advance-payment listing -> investigation, listings restricted
        int c1 = complaint("priya", "vikram", "iphone", null, null, storyIds.get("iphoneNeg"), "FAKE_LISTING", "HIGH",
                "Sealed iPhone 13 at half price, seller refuses to meet and wants ₹5,000 advance on UPI. Looks like a scam.",
                "UNDER_REVIEW", null, null, "safety", 5 * D - 60, null);
        evidence(c1, "priya", "listing-screenshot", "Screenshot of the listing and the chat asking for an advance.", 5 * D - 70);
        int c2 = complaint("rohan", "vikram", "copylaptop", null, null, null, "MISLEADING_DESCRIPTION", "MEDIUM",
                "This laptop listing copies Parth Shukla's listing word for word, including the battery health, at less than half "
                        + "the price.", "OPEN", null, null, null, 2 * D, null);
        audit(2, "vikram", null, c1, "START_CASE_REVIEW", "Case picked up for review", null, 4 * D);
        audit(2, "vikram", null, null, "FLAG_ACCOUNT", "Reported fake listing; similar listings copied from other students", null,
                4 * D - 30);
        audit(2, "vikram", null, null, "OPEN_INVESTIGATION", "Two reports and copied listings - checking all of this account's activity",
                null, 3 * D);
        audit(2, "vikram", null, null, "RESTRICT_LISTINGS", "Listings paused while the investigation is running",
                "3 live listings paused", 3 * D - 10);
        notify("vikram", "ACCOUNT", "Listings restricted", "You can't post or resume listings for 14 days. Reason: Listings paused "
                + "while the investigation is running.", null, null, null, null, null, 3 * D - 10, false);

        // Nikhil: overdue guitar
        int c3 = complaint("kabir", "nikhil", "guitar", storyIds.get("overdue"), null, null, "NON_RETURN", "HIGH",
                "My guitar was due back 6 days ago. Nikhil reads my messages but does not reply or return it.",
                "OPEN", null, null, null, 2 * D, null);
        evidence(c3, "kabir", null, "I have messaged him every day since the due date.", 2 * D - 5);
        audit(1, "nikhil", null, null, "FLAG_ACCOUNT", "Overdue rental reported by the owner; repeated late returns", null, D + 300);

        // Ishaan: harassment in chat -> warning
        int c8 = complaint("aanya", "ishaan", "kurta", null, null, storyIds.get("harassmentNeg"), "HARASSMENT", "HIGH",
                "He kept demanding my phone number in the chat after I said the outfit was not his size.",
                "RESOLVED", "UPHELD", "Messages were inappropriate. Formal warning issued.", "admin", 14 * D - 70, 13 * D);
        evidence(c8, "aanya", "chat-screenshot", null, 14 * D - 75);
        audit(1, "ishaan", null, c8, "START_CASE_REVIEW", "Case picked up for review", null, 13 * D + 300);
        audit(1, "ishaan", null, null, "WARN", "Asking for personal contact details after being declined is not allowed. Keep chats "
                + "about the listing.", null, 13 * D + 10);
        audit(1, "ishaan", null, c8, "RESOLVE_COMPLAINT", "Messages were inappropriate. Formal warning issued.", "Complaint upheld",
                13 * D);
        notify("ishaan", "ACCOUNT", "Warning from the LendLoop team", "Asking for personal contact details after being declined is not "
                + "allowed. Keep chats about the listing.", null, null, null, null, null, 13 * D + 10, true);

        // A complaint that was dismissed
        int c9 = complaint("pooja", "aditya", "grewal", null, null, null, "OTHER", "LOW",
                "The seller arrived 40 minutes late to the handoff at the library and did not apologise.",
                "DISMISSED", "NOT_UPHELD", "Late arrival was explained (lab ran over). No rule was broken.", "admin", 17 * D, 16 * D);
        audit(1, "aditya", null, c9, "DISMISS_COMPLAINT", "Late arrival was explained (lab ran over). No rule was broken.", null, 16 * D);

        // Shared phone: siblings - one flag reviewed and dismissed by an admin
        row("risk_flags", "user_id, indicator, severity, points, evidence, status, first_detected_at, last_detected_at, reviewed_by, "
                        + "reviewed_at", uid("tanvi"), "SHARED_REGISTRATION_DETAILS", "MEDIUM", 20,
                "Phone number also used by 1 other account (Sahil Arora). This can be legitimate, e.g. a shared family number; "
                        + "check before acting.", "DISMISSED", ago(9 * D), ago(9 * D), 2, ago(8 * D));
        audit(2, "tanvi", null, null, "DISMISS_FLAG", "Siblings sharing a family phone number; confirmed in person with both ID cards",
                "Details shared with other accounts", 8 * D);

        for (int c : new int[]{c1, c2, c3, c5}) {
            for (String admin : new String[]{"admin", "safety"}) {
                notify(admin, "COMPLAINT_UPDATE", "New report", "A new case (" + String.format("CASE-%04d", c) + ") needs review.",
                        null, null, null, null, c, c == c1 ? 5 * D - 60 : 2 * D, c != c2 && c != c3);
            }
        }
    }

    private Integer disputedSale;

    /** Writes the deferred rows (listings, conversations) and marks disputed payments. */
    private void flush() {
        List<String> payments = rows.get("payments");
        if (disputedSale != null && payments != null) {
            for (int i = 0; i < payments.size(); i++) {
                String r = payments.get(i);
                if (r.contains(", NULL, " + disputedSale + ", ") && r.contains("'SALE_PRICE'")) {
                    payments.set(i, r.replace("'PAID'", "'DISPUTED'"));
                }
            }
        }
        // Listings must come before everything that references them: rebuild the row order.
        Map<String, List<String>> ordered = new LinkedHashMap<>();
        Map<String, String> orderedCols = new LinkedHashMap<>();
        for (String t : new String[]{"users", "student_verifications"}) {
            move(t, ordered, orderedCols);
        }
        String itemCols = "id, owner_id, category_id, title, description, item_condition, listing_type, sale_price, rent_daily, "
                + "rent_weekly, security_deposit, late_fee_daily, headline_price, min_days, max_days, negotiable, pickup_location_id, "
                + "pickup_note, terms, image_path, status, removed_reason, expires_at, created_at, updated_at";
        List<String> itemRows = new ArrayList<>();
        for (Listing l : items.values()) {
            long expires = 60 * D - l.createdMin;
            String terms = l.type.equals("SALE") ? null : l.deposit > 0
                    ? "Refundable deposit at pickup. Please return it clean and on time." : "Please return it on time.";
            StringBuilder sb = new StringBuilder("(");
            Object[] v = {l.id, uid(l.owner), l.category, l.title, l.description, l.condition, l.type,
                    l.salePrice == null ? null : money(l.salePrice), l.daily == null ? null : money(l.daily),
                    l.weekly == null ? null : money(l.weekly), money(l.deposit), money(l.lateFee),
                    money(l.salePrice != null ? l.salePrice : l.daily != null ? l.daily : 0), l.min, l.max, l.negotiable,
                    locations.get(l.location), l.note, terms, l.image, l.status, l.removedReason,
                    l.status.equals("EXPIRED") ? ago(Math.max(D, -expires)) : expires > 0 ? ahead(expires) : ago(-expires),
                    ago(l.createdMin), ago(Math.max(1, l.updatedMin))};
            for (int i = 0; i < v.length; i++) {
                sb.append(i == 0 ? "" : ", ").append(literal(v[i]));
            }
            itemRows.add(sb.append(')').toString());
        }
        ordered.put("listings", itemRows);
        orderedCols.put("listings", itemCols);
        move("availability_blocks", ordered, orderedCols);
        move("wishlist_items", ordered, orderedCols);
        move("listing_views", ordered, orderedCols);
        List<String> negRows = new ArrayList<>();
        for (Neg n : negotiations) {
            negRows.add("(" + n.id + ", " + n.item.id + ", " + uid(n.buyer) + ", '" + n.status + "', " + ago(n.lastMin).sql() + ", "
                    + ago(n.createdMin).sql() + ")");
        }
        ordered.put("negotiations", negRows);
        orderedCols.put("negotiations", "id, listing_id, buyer_id, status, last_activity_at, created_at");
        for (String t : new String[]{"offers", "messages", "rentals", "sales", "payments", "handoff_codes", "reviews",
                "complaints", "complaint_evidence", "notifications", "risk_flags", "admin_actions"}) {
            move(t, ordered, orderedCols);
        }
        rows.clear();
        columns.clear();
        rows.putAll(ordered);
        columns.putAll(orderedCols);
    }

    private void move(String table, Map<String, List<String>> into, Map<String, String> cols) {
        if (rows.containsKey(table)) {
            into.put(table, rows.get(table));
            cols.put(table, columns.get(table));
        }
    }
}
