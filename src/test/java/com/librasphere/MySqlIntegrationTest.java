package com.librasphere;

import com.librasphere.dto.CatalogDtos;
import com.librasphere.dto.CirculationDtos;
import com.librasphere.entity.AppUser;
import com.librasphere.entity.Member;
import com.librasphere.repository.AppUserRepository;
import com.librasphere.repository.CategoryRepository;
import com.librasphere.repository.MemberRepository;
import com.librasphere.service.CatalogService;
import com.librasphere.service.CirculationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_IT", matches = "true")
class MySqlIntegrationTest {

    @Autowired private CatalogService catalogService;
    @Autowired private CirculationService circulationService;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private AppUserRepository userRepository;
    @Autowired private MemberRepository memberRepository;

    @Test
    @Transactional
    void flywaySchemaSeedAndTransactionalCirculationWorkAgainstMySql() {
        AppUser librarian = userRepository.findByUsernameIgnoreCase("librarian").orElseThrow();
        Member member = memberRepository.findByMemberCodeIgnoreCase("MEM-2026-0001").orElseThrow();
        Long categoryId = categoryRepository.findAll().get(0).getId();

        CatalogDtos.BookResponse book = catalogService.createBook(
                new CatalogDtos.BookRequest(
                        "MySQL Integration Handbook",
                        "9781492080510",
                        null,
                        "O'Reilly Media",
                        categoryId,
                        2025,
                        "English",
                        "Integration test book",
                        "1st Edition",
                        350,
                        null,
                        List.of(),
                        List.of("Integration Author"),
                        1,
                        "Z-999"
                ),
                librarian
        );
        assertEquals(1L, book.availableCopies());

        Long copyId = catalogService.getCopiesByBook(book.id()).get(0).id();
        CirculationDtos.BookLoanResponse loan = circulationService.issueBook(
                new CirculationDtos.IssueBookRequest(member.getId(), copyId, 14, "IT test"),
                librarian
        );
        assertNotNull(loan.loanCode());
        assertEquals(0L, catalogService.getBookDetails(book.id()).availableCopies());

        CirculationDtos.BookLoanResponse returned = circulationService.returnBook(
                new CirculationDtos.ReturnBookRequest(loan.id(), null, "Clean", false, false, null),
                librarian
        );
        assertEquals("RETURNED", returned.status().name());
        assertEquals(1L, catalogService.getBookDetails(book.id()).availableCopies());
    }
}
