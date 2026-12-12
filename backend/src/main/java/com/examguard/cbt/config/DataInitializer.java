package com.examguard.cbt.config;

import com.examguard.cbt.model.*;
import com.examguard.cbt.repository.ExamAttemptRepository;
import com.examguard.cbt.repository.ExamTestRepository;
import com.examguard.cbt.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final ExamTestRepository testRepository;
    private final ExamAttemptRepository attemptRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository,
                           ExamTestRepository testRepository,
                           ExamAttemptRepository attemptRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.testRepository = testRepository;
        this.attemptRepository = attemptRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        // 1. Seed Admin
        User admin = userRepository.findByUsername("admin").orElseGet(() -> {
            User u = new User(
                    "admin",
                    "admin@examguard.com",
                    passwordEncoder.encode("admin123"),
                    "Prof. Sharma (Admin)",
                    Role.ROLE_ADMIN
            );
            return userRepository.save(u);
        });

        // 2. Seed Students
        User student1 = userRepository.findByUsername("student").orElseGet(() -> {
            User u = new User(
                    "student",
                    "student@examguard.com",
                    passwordEncoder.encode("student123"),
                    "Aryan Patel",
                    Role.ROLE_STUDENT
            );
            return userRepository.save(u);
        });

        User student2 = userRepository.findByUsername("priya").orElseGet(() -> {
            User u = new User(
                    "priya",
                    "priya@examguard.com",
                    passwordEncoder.encode("student123"),
                    "Priya Verma",
                    Role.ROLE_STUDENT
            );
            return userRepository.save(u);
        });

        logger.info("Default users seeded: admin/admin123, student/student123, priya/student123");

        // 3. Seed Sample Exam Tests if none exist
        if (testRepository.count() == 0) {
            ExamTest csTest = new ExamTest(
                    "Computer Science & Core Engineering Assessment",
                    "Covers Data Structures, Algorithms, OS, Networking, and Database Systems with strict proctoring.",
                    "Computer Science",
                    15,
                    1.0,
                    0.25,
                    "strict",
                    admin
            );

            List<ExamQuestion> csQuestions = new ArrayList<>();
            csQuestions.add(new ExamQuestion(1, "Which data structure follows the Last In First Out (LIFO) principle?", "Data Structures",
                    List.of("Queue", "Stack", "Binary Search Tree", "Linked List"), 1, "Stack follows LIFO. Elements are inserted and removed from the top."));
            csQuestions.add(new ExamQuestion(2, "What is the average time complexity of searching an element in a balanced BST?", "Algorithms",
                    List.of("O(1)", "O(N)", "O(log N)", "O(N log N)"), 2, "Balanced BST height is log N, giving O(log N) lookup time."));
            csQuestions.add(new ExamQuestion(3, "In relational databases, which ACID property ensures full transaction completion or rollback?", "Databases & SQL",
                    List.of("Atomicity", "Consistency", "Isolation", "Durability"), 0, "Atomicity ('All or Nothing') guarantees no partial updates."));
            csQuestions.add(new ExamQuestion(4, "Which of the following conditions is NOT a necessary Coffman condition for deadlock?", "Operating Systems",
                    List.of("Mutual Exclusion", "Hold and Wait", "Preemption Allowed", "Circular Wait"), 2, "Deadlock requires No Preemption. If preemption is allowed, deadlock cannot occur."));
            csQuestions.add(new ExamQuestion(5, "Which layer of the OSI model handles end-to-end packet routing across networks?", "Computer Networks",
                    List.of("Data Link Layer", "Network Layer", "Transport Layer", "Application Layer"), 1, "The Network Layer (Layer 3) routes packets via IP addresses."));

            csTest.setQuestions(csQuestions);
            ExamTest savedCsTest = testRepository.save(csTest);

            // 4. Seed Aptitude Test
            ExamTest aptTest = new ExamTest(
                    "General Aptitude & Logical Reasoning Mock",
                    "Speed math, number series, syllogisms, and deductive aptitude.",
                    "Aptitude",
                    10,
                    2.0,
                    0.5,
                    "strict",
                    admin
            );

            List<ExamQuestion> aptQuestions = new ArrayList<>();
            aptQuestions.add(new ExamQuestion(1, "If a train traveling at 72 km/h crosses a 200m platform in 20 seconds, what is the length of the train?", "Quantitative & Logic",
                    List.of("150 meters", "200 meters", "250 meters", "300 meters"), 1, "Speed = 20 m/s. In 20s distance = 400m. Train length = 400 - 200 = 200m."));
            aptQuestions.add(new ExamQuestion(2, "Complete the series: 2, 6, 12, 20, 30, ?", "Quantitative & Logic",
                    List.of("40", "42", "44", "48"), 1, "Differences are +4, +6, +8, +10, +12 -> 30 + 12 = 42."));

            aptTest.setQuestions(aptQuestions);
            testRepository.save(aptTest);

            // 5. Seed a past attempt for Priya on CS Test
            ExamAttempt attemptPriya = new ExamAttempt();
            attemptPriya.setAttemptCode(UUID.randomUUID().toString());
            attemptPriya.setTest(savedCsTest);
            attemptPriya.setStudent(student2);
            attemptPriya.setTotalQuestions(5);
            attemptPriya.setAttemptedCount(5);
            attemptPriya.setCorrectCount(4);
            attemptPriya.setIncorrectCount(1);
            attemptPriya.setUnattemptedCount(0);
            attemptPriya.setMaxMarks(5.0);
            attemptPriya.setTotalScore(3.75); // 4 * 1.0 - 1 * 0.25 = 3.75
            attemptPriya.setPercentage(75.0);
            attemptPriya.setAccuracy(80.0);
            attemptPriya.setTimeSpentSeconds(340);
            attemptPriya.setTabSwitchCount(0);
            attemptPriya.setIntegrityStatus("CLEAN");
            attemptPriya.setStatus("COMPLETED");
            attemptPriya.setStartedAt(LocalDateTime.now().minusHours(2));
            attemptPriya.setSubmittedAt(LocalDateTime.now().minusHours(2).plusMinutes(6));
            attemptPriya.setAnswersJson("{\"1\":1,\"2\":2,\"3\":0,\"4\":1,\"5\":1}");
            attemptPriya.setTopicBreakdownJson("[{\"topic\":\"Data Structures\",\"totalQuestions\":1,\"correct\":1,\"incorrect\":0,\"unattempted\":0,\"score\":1.0,\"maxScore\":1.0,\"accuracyPercentage\":100.0},{\"topic\":\"Algorithms\",\"totalQuestions\":1,\"correct\":1,\"incorrect\":0,\"unattempted\":0,\"score\":1.0,\"maxScore\":1.0,\"accuracyPercentage\":100.0},{\"topic\":\"Databases & SQL\",\"totalQuestions\":1,\"correct\":1,\"incorrect\":0,\"unattempted\":0,\"score\":1.0,\"maxScore\":1.0,\"accuracyPercentage\":100.0},{\"topic\":\"Operating Systems\",\"totalQuestions\":1,\"correct\":0,\"incorrect\":1,\"unattempted\":0,\"score\":-0.25,\"maxScore\":1.0,\"accuracyPercentage\":0.0},{\"topic\":\"Computer Networks\",\"totalQuestions\":1,\"correct\":1,\"incorrect\":0,\"unattempted\":0,\"score\":1.0,\"maxScore\":1.0,\"accuracyPercentage\":100.0}]");

            attemptRepository.save(attemptPriya);

            logger.info("Seeded 2 sample tests and 1 initial student attempt for leaderboard testing.");
        }
    }
}
