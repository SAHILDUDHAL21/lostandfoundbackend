package com.sahil.lostandfound.config;

import com.sahil.lostandfound.entity.*;
import com.sahil.lostandfound.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordService passwordService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Environment env;

    @Override
    public void run(String... args) throws Exception {
        // Automatically alter existing PostgreSQL columns to TEXT to support unlimited base64 image strings and add email columns
        try {
            jdbcTemplate.execute("ALTER TABLE items ALTER COLUMN image TYPE TEXT;");
            jdbcTemplate.execute("ALTER TABLE items ALTER COLUMN finder_avatar TYPE TEXT;");
            jdbcTemplate.execute("ALTER TABLE items ALTER COLUMN description TYPE TEXT;");
            jdbcTemplate.execute("ALTER TABLE items ADD COLUMN IF NOT EXISTS finder_email VARCHAR(255);");

            jdbcTemplate.execute("ALTER TABLE claims ALTER COLUMN avatar TYPE TEXT;");
            jdbcTemplate.execute("ALTER TABLE claims ADD COLUMN IF NOT EXISTS user_email VARCHAR(255);");

            jdbcTemplate.execute("ALTER TABLE comments ALTER COLUMN avatar TYPE TEXT;");
            jdbcTemplate.execute("ALTER TABLE comments ADD COLUMN IF NOT EXISTS user_email VARCHAR(255);");

            jdbcTemplate.execute("ALTER TABLE users ALTER COLUMN avatar TYPE TEXT;");

            jdbcTemplate.execute("ALTER TABLE scammers ALTER COLUMN avatar TYPE TEXT;");
            jdbcTemplate.execute("ALTER TABLE scammers ADD COLUMN IF NOT EXISTS email VARCHAR(255);");

            System.out.println(">>> Successfully checked PostgreSQL columns and added user_email/finder_email fields!");
        } catch (Exception e) {
            System.out.println(">>> Database column check complete: " + e.getMessage());
        }

        // Separate try-block: lookup indexes keep working even if an ALTER above
        // is incompatible with an existing schema
        try {
            jdbcTemplate.execute("CREATE INDEX IF NOT EXISTS idx_items_finder_email ON items (finder_email);");
            jdbcTemplate.execute("CREATE INDEX IF NOT EXISTS idx_claims_item_id ON claims (item_id);");
            jdbcTemplate.execute("CREATE INDEX IF NOT EXISTS idx_comments_item_id ON comments (item_id);");
        } catch (Exception e) {
            System.out.println(">>> Index creation skipped: " + e.getMessage());
        }

        // One-time migration: hash plaintext passwords left over from the old auth system
        try {
            List<User> legacyUsers = userRepository.findAll();
            List<User> toUpgrade = new ArrayList<>();
            for (User u : legacyUsers) {
                if (u.getPassword() != null && !u.getPassword().startsWith("$2")) {
                    u.setPassword(passwordService.encode(u.getPassword()));
                    toUpgrade.add(u);
                }
            }
            if (!toUpgrade.isEmpty()) {
                userRepository.saveAll(toUpgrade);
                System.out.println(">>> Migrated " + toUpgrade.size() + " plaintext password(s) to BCrypt.");
            }
        } catch (Exception e) {
            System.out.println(">>> Password migration skipped: " + e.getMessage());
        }

        // No demo seeding: the database starts EMPTY of posts and scammers.
        // Users create their own items/claims/comments/scammer flags via the API.

        // Super Admin is seeded ONLY from environment variables — nothing is
        // hardcoded. On Render/local: SUPER_ADMIN_USERNAME + SUPER_ADMIN_PASSWORD.
        try {
            String adminUsername = env.getProperty("super-admin.username", "").trim();
            String adminPassword = env.getProperty("super-admin.password", "");

            if (!adminUsername.isBlank() && !adminPassword.isBlank()) {
                // The username doubles as the login email for /api/auth/login
                String normalizedEmail = adminUsername.toLowerCase();

                User admin = userRepository.findByEmail(normalizedEmail).orElseGet(() -> {
                    User created = new User();
                    created.setEmail(normalizedEmail);
                    created.setFullName("Super Admin");
                    created.setPhone("");
                    created.setAvatar("data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 100 100'><circle cx='50' cy='50' r='50' fill='%2317120d'/><circle cx='50' cy='40' r='20' fill='%23FFCC00'/><path d='M20,85 C20,65 35,60 50,60 C65,60 80,65 80,85 Z' fill='%23FFCC00'/></svg>");
                    created.setPassword(passwordService.encode(adminPassword));
                    created.setRole("SUPER_ADMIN");
                    return userRepository.save(created);
                });

                // Upgrade an existing account by the same email to SUPER_ADMIN
                if (!"SUPER_ADMIN".equalsIgnoreCase(admin.getRole() == null ? "" : admin.getRole())) {
                    admin.setRole("SUPER_ADMIN");
                }

                // Env stays authoritative: if the stored password no longer matches
                // the env password (e.g. this email was registered earlier as a
                // normal user), reset it so the env credentials always log in.
                if (!passwordService.matches(adminPassword, admin.getPassword())) {
                    admin.setPassword(passwordService.encode(adminPassword));
                }
                userRepository.save(admin);
                System.out.println(">>> Super admin ensured for '" + adminUsername + "' (role=SUPER_ADMIN).");
            } else {
                System.out.println(">>> SUPER_ADMIN_USERNAME / SUPER_ADMIN_PASSWORD not set — no admin seeded.");
            }
        } catch (Exception e) {
            System.out.println(">>> Super admin seeding skipped: " + e.getMessage());
        }
    }
}
