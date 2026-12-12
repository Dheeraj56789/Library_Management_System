package com.librasphere.config;

import com.librasphere.entity.*;
import com.librasphere.entity.enums.*;
import com.librasphere.repository.*;
import com.librasphere.validation.CodeGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final Environment environment;
    private final AppUserRepository userRepository;
    private final RoleRepository roleRepository;
    private final MemberRepository memberRepository;
    private final CategoryRepository categoryRepository;
    private final PublisherRepository publisherRepository;
    private final AuthorRepository authorRepository;
    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final BookLoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final FineRepository fineRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.admin.username:}")
    private String bootstrapAdminUsername;

    @Value("${app.bootstrap.admin.email:}")
    private String bootstrapAdminEmail;

    @Value("${app.bootstrap.admin.password:}")
    private String bootstrapAdminPassword;

    @Value("${app.dev.seed.enabled:false}")
    private boolean devSeedEnabled;

    @Value("${app.dev.seed.admin-password:}")
    private String devAdminPassword;

    @Value("${app.dev.seed.librarian-password:}")
    private String devLibrarianPassword;

    @Value("${app.dev.seed.member-password:}")
    private String devMemberPassword;

    public DataSeeder(Environment environment,
                      AppUserRepository userRepository,
                      RoleRepository roleRepository,
                      MemberRepository memberRepository,
                      CategoryRepository categoryRepository,
                      PublisherRepository publisherRepository,
                      AuthorRepository authorRepository,
                      BookRepository bookRepository,
                      BookCopyRepository bookCopyRepository,
                      BookLoanRepository loanRepository,
                      ReservationRepository reservationRepository,
                      FineRepository fineRepository,
                      NotificationRepository notificationRepository,
                      AuditLogRepository auditLogRepository,
                      PasswordEncoder passwordEncoder) {
        this.environment = environment;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.memberRepository = memberRepository;
        this.categoryRepository = categoryRepository;
        this.publisherRepository = publisherRepository;
        this.authorRepository = authorRepository;
        this.bookRepository = bookRepository;
        this.bookCopyRepository = bookCopyRepository;
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.fineRepository = fineRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        bootstrapAdminIfConfigured();

        boolean isDev = Arrays.asList(environment.getActiveProfiles()).contains("dev");
        if (isDev && devSeedEnabled && userRepository.count() == 0) {
            log.info("Development profile active: seeding LibraSphere sample data...");
            seedDevelopmentData();
        }
    }

    private void bootstrapAdminIfConfigured() {
        if (bootstrapAdminUsername == null || bootstrapAdminUsername.isBlank()
                || bootstrapAdminPassword == null || bootstrapAdminPassword.isBlank()) {
            return;
        }
        if (userRepository.existsByUsernameIgnoreCase(bootstrapAdminUsername.trim())) {
            return;
        }
        Role adminRole = roleRepository.findByName(RoleName.ROLE_ADMIN).orElse(null);
        if (adminRole == null) return;

        AppUser admin = new AppUser();
        admin.setUsername(bootstrapAdminUsername.trim());
        admin.setEmail(bootstrapAdminEmail != null && !bootstrapAdminEmail.isBlank()
                ? bootstrapAdminEmail.trim().toLowerCase()
                : bootstrapAdminUsername.trim() + "@librasphere.local");
        admin.setFullName("System Administrator");
        admin.setPasswordHash(passwordEncoder.encode(bootstrapAdminPassword));
        admin.setEnabled(true);
        admin.getRoles().add(adminRole);
        userRepository.save(admin);
        log.info("Bootstrapped initial ADMIN user '{}'.", admin.getUsername());
    }

    private void seedDevelopmentData() {
        Role adminRole = roleRepository.findByName(RoleName.ROLE_ADMIN).orElseThrow();
        Role librarianRole = roleRepository.findByName(RoleName.ROLE_LIBRARIAN).orElseThrow();
        Role memberRole = roleRepository.findByName(RoleName.ROLE_MEMBER).orElseThrow();

        AppUser admin = createUser("admin", "admin@librasphere.dev", "Dr. Eleanor Vance", "+1-555-0101", devAdminPassword, Set.of(adminRole));
        AppUser librarian = createUser("librarian", "librarian@librasphere.dev", "Marcus Sterling", "+1-555-0102", devLibrarianPassword, Set.of(librarianRole));
        AppUser memberUser1 = createUser("member", "member@librasphere.dev", "Aarav Sharma", "+1-555-0103", devMemberPassword, Set.of(memberRole));
        AppUser memberUser2 = createUser("sophia.chen", "sophia.chen@librasphere.dev", "Sophia Chen", "+1-555-0104", devMemberPassword, Set.of(memberRole));
        AppUser memberUser3 = createUser("liam.patel", "liam.patel@librasphere.dev", "Liam Patel", "+1-555-0105", devMemberPassword, Set.of(memberRole));

        Member m1 = createMember(memberUser1, "MEM-2026-0001", "742 Evergreen Terrace, Suite 4B", LocalDate.now().minusMonths(4), LocalDate.now().plusMonths(8), MembershipStatus.ACTIVE, 5);
        Member m2 = createMember(memberUser2, "MEM-2026-0002", "210 University Ave, Apt 12", LocalDate.now().minusMonths(6), LocalDate.now().plusMonths(6), MembershipStatus.ACTIVE, 6);
        Member m3 = createMember(memberUser3, "MEM-2026-0003", "88 Harbor View Rd", LocalDate.now().minusMonths(10), LocalDate.now().plusDays(10), MembershipStatus.ACTIVE, 4);

        Category cs = createCategory("Computer Science", "Software engineering, algorithms, databases, and distributed systems.", "#2563EB");
        Category sci = createCategory("Science & Physics", "Physics, mathematics, cosmology, and empirical discovery.", "#0EA5E9");
        Category lit = createCategory("Classic Literature", "Timeless novels, essays, and literary masterpieces.", "#6366F1");
        Category hist = createCategory("History & Philosophy", "World civilizations, governance, and philosophical inquiry.", "#0D9488");
        Category econ = createCategory("Economics & Strategy", "Markets, behavioral economics, and organizational leadership.", "#D97706");

        Publisher oreilly = createPublisher("O'Reilly Media", "https://www.oreilly.com", "Sebastopol, CA");
        Publisher mitPress = createPublisher("MIT Press", "https://mitpress.mit.edu", "Cambridge, MA");
        Publisher addison = createPublisher("Addison-Wesley", "https://www.pearson.com", "Boston, MA");
        Publisher penguin = createPublisher("Penguin Classics", "https://www.penguin.com", "London, UK");

        Author martin = createAuthor("Robert C. Martin", "Software engineer and author of Clean Code.", "American");
        Author kleppmann = createAuthor("Martin Kleppmann", "Distributed systems researcher at Cambridge.", "German-British");
        Author bloch = createAuthor("Joshua Bloch", "Architect of the Java Collections Framework.", "American");
        Author cormen = createAuthor("Thomas H. Cormen", "Professor of Computer Science and co-author of CLRS.", "American");
        Author sagan = createAuthor("Carl Sagan", "Astronomer, astrophysicist, and science communicator.", "American");
        Author orwell = createAuthor("George Orwell", "English novelist and essayist.", "British");
        Author kahneman = createAuthor("Daniel Kahneman", "Nobel laureate in Economic Sciences.", "Israeli-American");
        Author fowler = createAuthor("Martin Fowler", "Chief Scientist at Thoughtworks and software architect.", "British");

        Book b1 = createBook("Designing Data-Intensive Applications", "9781449373320", oreilly, cs, 2017, "English",
                "The big ideas behind reliable, scalable, and maintainable distributed data systems.", "1st Edition", 616, Set.of(kleppmann));
        Book b2 = createBook("Effective Java", "9780134685991", addison, cs, 2018, "English",
                "Definitive best-practice guide to the Java platform, generics, lambdas, and concurrency.", "3rd Edition", 412, Set.of(bloch));
        Book b3 = createBook("Clean Code", "9780132350884", addison, cs, 2008, "English",
                "A handbook of agile software craftsmanship with practical principles and refactoring case studies.", "1st Edition", 464, Set.of(martin));
        Book b4 = createBook("Introduction to Algorithms", "9780262046305", mitPress, cs, 2022, "English",
                "Comprehensive textbook covering data structures, graph algorithms, dynamic programming, and NP-completeness.", "4th Edition", 1312, Set.of(cormen));
        Book b5 = createBook("Refactoring", "9780134757599", addison, cs, 2018, "English",
                "Improving the design of existing code with cataloged transformations and testing discipline.", "2nd Edition", 448, Set.of(fowler));
        Book b6 = createBook("Cosmos", "9780345539434", penguin, sci, 2013, "English",
                "Journey across cosmic evolution, planetary science, and the history of scientific inquiry.", "Reprint", 432, Set.of(sagan));
        Book b7 = createBook("Nineteen Eighty-Four", "9780141036144", penguin, lit, 2008, "English",
                "Dystopian classic examining surveillance, truth, and political power.", "Centenary Edition", 336, Set.of(orwell));
        Book b8 = createBook("Thinking, Fast and Slow", "9780141033570", penguin, econ, 2012, "English",
                "Exploration of the two systems that drive human judgment, heuristics, and decision-making.", "1st Edition", 512, Set.of(kahneman));

        List<BookCopy> b1Copies = createCopies(b1, 2, "A-101");
        List<BookCopy> b2Copies = createCopies(b2, 3, "A-104");
        List<BookCopy> b3Copies = createCopies(b3, 2, "A-108");
        createCopies(b4, 3, "A-112");
        createCopies(b5, 2, "A-115");
        List<BookCopy> b6Copies = createCopies(b6, 2, "B-201");
        createCopies(b7, 4, "C-305");
        createCopies(b8, 3, "D-402");

        LocalDateTime now = LocalDateTime.now();

        // Active loan for m1 on b1 copy 1
        BookLoan activeLoan1 = createLoan("LN-2026-000101", m1, b1Copies.get(0), librarian, null,
                now.minusDays(5), now.plusDays(9), null, 0, LoanStatus.ACTIVE);
        b1Copies.get(0).setStatus(CopyStatus.ISSUED);
        bookCopyRepository.save(b1Copies.get(0));

        // Active loan for m2 on b1 copy 2 (so b1 has 0 available copies -> reservable!)
        createLoan("LN-2026-000102", m2, b1Copies.get(1), librarian, null,
                now.minusDays(3), now.plusDays(11), null, 0, LoanStatus.ACTIVE);
        b1Copies.get(1).setStatus(CopyStatus.ISSUED);
        bookCopyRepository.save(b1Copies.get(1));

        // Overdue loan for m1 on b3 copy 1
        createLoan("LN-2026-000103", m1, b3Copies.get(0), librarian, null,
                now.minusDays(19), now.minusDays(5), null, 0, LoanStatus.OVERDUE);
        b3Copies.get(0).setStatus(CopyStatus.ISSUED);
        bookCopyRepository.save(b3Copies.get(0));

        // Returned overdue loan with unpaid fine for m2
        BookLoan returnedLate = createLoan("LN-2026-000104", m2, b2Copies.get(0), librarian, librarian,
                now.minusDays(22), now.minusDays(8), now.minusDays(4), 1, LoanStatus.RETURNED);
        Fine unpaidFine = new Fine();
        unpaidFine.setFineCode("FIN-2026-000101");
        unpaidFine.setLoan(returnedLate);
        unpaidFine.setMember(m2);
        unpaidFine.setOverdueDays(4);
        unpaidFine.setDailyRate(new BigDecimal("1.50"));
        unpaidFine.setAmount(new BigDecimal("6.00"));
        unpaidFine.setPaidAmount(BigDecimal.ZERO);
        unpaidFine.setStatus(FineStatus.UNPAID);
        unpaidFine.setReason("Overdue return by 4 day(s) for 'Effective Java'");
        fineRepository.save(unpaidFine);

        // Historical returned loans across past months for dashboard chart
        createLoan("LN-2026-000090", m3, b6Copies.get(0), librarian, librarian,
                now.minusMonths(2).minusDays(10), now.minusMonths(2).plusDays(4), now.minusMonths(2).plusDays(2), 0, LoanStatus.RETURNED);
        createLoan("LN-2026-000091", m1, b2Copies.get(1), librarian, librarian,
                now.minusMonths(1).minusDays(14), now.minusMonths(1), now.minusMonths(1).minusDays(1), 0, LoanStatus.RETURNED);

        // Waiting reservation on b1 (0 available copies) for m3
        Reservation res = new Reservation();
        res.setReservationCode("RES-2026-000101");
        res.setBook(b1);
        res.setMember(m3);
        res.setQueuePosition(1);
        res.setStatus(ReservationStatus.WAITING);
        res.setReservedAt(now.minusHours(12));
        reservationRepository.save(res);

        // Sample notifications
        Notification n1 = new Notification();
        n1.setUser(memberUser1);
        n1.setType(NotificationType.BOOK_OVERDUE);
        n1.setTitle("Book Overdue: Clean Code");
        n1.setMessage("Loan LN-2026-000103 is overdue. Please return it to avoid additional fines.");
        n1.setReferenceType("LOAN");
        n1.setReferenceId(activeLoan1.getId());
        notificationRepository.save(n1);

        Notification n2 = new Notification();
        n2.setUser(memberUser1);
        n2.setType(NotificationType.BOOK_ISSUED);
        n2.setTitle("Book Issued: Designing Data-Intensive Applications");
        n2.setMessage("Due date: " + activeLoan1.getDueDate().toLocalDate());
        n2.setReferenceType("LOAN");
        n2.setReferenceId(activeLoan1.getId());
        notificationRepository.save(n2);

        AuditLog logEntry = new AuditLog();
        logEntry.setActorUser(admin);
        logEntry.setActorUsername(admin.getUsername());
        logEntry.setAction("SEED_DEV_DATA");
        logEntry.setEntityType("SYSTEM");
        logEntry.setDetails("Initialized LibraSphere development catalog and demo accounts.");
        logEntry.setIpAddress("127.0.0.1");
        auditLogRepository.save(logEntry);
    }

    private AppUser createUser(String username, String email, String fullName, String phone, String rawPassword, Set<Role> roles) {
        AppUser u = new AppUser();
        u.setUsername(username);
        u.setEmail(email);
        u.setFullName(fullName);
        u.setPhone(phone);
        u.setPasswordHash(passwordEncoder.encode(rawPassword));
        u.setEnabled(true);
        u.setRoles(roles);
        return userRepository.save(u);
    }

    private Member createMember(AppUser user, String code, String address, LocalDate start, LocalDate expiry,
                                MembershipStatus status, int limit) {
        Member m = new Member();
        m.setUser(user);
        m.setMemberCode(code);
        m.setAddress(address);
        m.setMembershipStartDate(start);
        m.setMembershipExpiryDate(expiry);
        m.setMembershipStatus(status);
        m.setMaxBorrowLimit(limit);
        return memberRepository.save(m);
    }

    private Category createCategory(String name, String description, String color) {
        Category c = new Category();
        c.setName(name);
        c.setSlug(CodeGenerator.toSlug(name));
        c.setDescription(description);
        c.setColorCode(color);
        return categoryRepository.save(c);
    }

    private Publisher createPublisher(String name, String website, String address) {
        Publisher p = new Publisher();
        p.setName(name);
        p.setWebsite(website);
        p.setAddress(address);
        return publisherRepository.save(p);
    }

    private Author createAuthor(String name, String bio, String nationality) {
        Author a = new Author();
        a.setName(name);
        a.setBiography(bio);
        a.setNationality(nationality);
        return authorRepository.save(a);
    }

    private Book createBook(String title, String isbn, Publisher pub, Category cat, int year, String lang,
                            String desc, String edition, int pages, Set<Author> authors) {
        Book b = new Book();
        b.setTitle(title);
        b.setIsbn(isbn);
        b.setPublisher(pub);
        b.setCategory(cat);
        b.setPublicationYear(year);
        b.setLanguage(lang);
        b.setDescription(desc);
        b.setEdition(edition);
        b.setPageCount(pages);
        b.setAuthors(authors);
        return bookRepository.save(b);
    }

    private List<BookCopy> createCopies(Book book, int count, String shelf) {
        List<BookCopy> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BookCopy c = new BookCopy();
            c.setBook(book);
            c.setCopyCode(CodeGenerator.generateCode("CPY"));
            c.setBarcode(CodeGenerator.generateCode("LS"));
            c.setStatus(CopyStatus.AVAILABLE);
            c.setShelfLocation(shelf);
            c.setConditionNotes("Mint condition");
            c.setAcquiredAt(LocalDate.now().minusMonths(3));
            list.add(bookCopyRepository.save(c));
        }
        return list;
    }

    private BookLoan createLoan(String code, Member member, BookCopy copy, AppUser issuedBy, AppUser returnedTo,
                                LocalDateTime issueDate, LocalDateTime dueDate, LocalDateTime returnDate,
                                int renewals, LoanStatus status) {
        BookLoan loan = new BookLoan();
        loan.setLoanCode(code);
        loan.setMember(member);
        loan.setBookCopy(copy);
        loan.setIssuedByUser(issuedBy);
        loan.setReturnedToUser(returnedTo);
        loan.setIssueDate(issueDate);
        loan.setDueDate(dueDate);
        loan.setReturnDate(returnDate);
        loan.setRenewalCount(renewals);
        loan.setStatus(status);
        return loanRepository.save(loan);
    }
}
