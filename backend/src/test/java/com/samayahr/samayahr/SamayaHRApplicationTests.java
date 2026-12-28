package com.samayahr.samayahr;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.ActiveProfiles;
import com.samayahr.samayahr.SamayaHRApplication;
import com.samayahr.entity.AttendanceSession;
import com.samayahr.entity.CorrectionRequest;
import com.samayahr.entity.PayrollHistory;
import com.samayahr.entity.User;
import com.samayahr.repository.AttendanceSessionRepository;
import com.samayahr.repository.CorrectionRequestRepository;
import com.samayahr.repository.PayrollHistoryRepository;
import com.samayahr.repository.UserRepository;

@SpringBootTest(classes = SamayaHRApplication.class)
@ActiveProfiles("test")
class SamayaHRApplicationTests {

	@Autowired
	private DataSource dataSource;

	@Autowired
	private AttendanceSessionRepository attendanceSessions;

	@Autowired
	private UserRepository users;

	@Autowired
	private PayrollHistoryRepository payrolls;

	@Autowired
	private CorrectionRequestRepository corrections;

	@Test
	void contextLoadsWithIsolatedInMemoryDatabase() throws SQLException {
		try (Connection connection = dataSource.getConnection()) {
			assertTrue(connection.getMetaData().getURL().startsWith("jdbc:h2:mem:samayahr_test"));
		}
	}

	@Test
	@Transactional
	void attendanceDateQueriesRunAndKeepTenantCompanyScope() {
		User companyAEmployee = saveEmployee("phase5-a@example.invalid", "tenant-a", 10L);
		User companyBEmployee = saveEmployee("phase5-b@example.invalid", "tenant-b", 10L);
		User otherCompanyEmployee = saveEmployee("phase5-c@example.invalid", "tenant-a", 20L);

		saveAttendance(companyAEmployee.getId(), LocalDate.now());
		saveAttendance(companyBEmployee.getId(), LocalDate.now());
		saveAttendance(otherCompanyEmployee.getId(), LocalDate.now());
		saveAttendance(companyAEmployee.getId(), LocalDate.now().minusDays(1));

		assertEquals(1, attendanceSessions.findTodaysSessionsByTenantCompany("tenant-a", 10L).size());
		assertEquals(1, attendanceSessions.countPresentTodayByTenantCompany("tenant-a", 10L));
		assertEquals(1, attendanceSessions.countByStatusTodayByTenantCompany(
				AttendanceSession.AttendanceStatus.PRESENT, "tenant-a", 10L));
		assertEquals(1, attendanceSessions.findByEmployeeIdAndDate(companyAEmployee.getId(), LocalDate.now()).size());
		assertEquals(2, attendanceSessions.findByEmployeeIdAndDateRange(
				companyAEmployee.getId(), LocalDate.now().minusDays(1), LocalDate.now()).size());
		assertEquals(1, attendanceSessions.findByTenantCompanyAndDateRange(
				"tenant-a", 10L, LocalDate.now(), LocalDate.now()).size());
	}

	@Test
	@Transactional
	void payrollDepartmentQueryKeepsTenantAndCompanyScope() {
		User companyAEmployee = saveEmployee("payroll-a@example.invalid", "payroll-tenant", 10L);
		User otherCompanyEmployee = saveEmployee("payroll-b@example.invalid", "payroll-tenant", 20L);
		companyAEmployee.setDepartment("Engineering");
		otherCompanyEmployee.setDepartment("Engineering");
		users.save(companyAEmployee);
		users.save(otherCompanyEmployee);

		savePayroll(companyAEmployee, LocalDate.of(2026, 5, 1));
		savePayroll(otherCompanyEmployee, LocalDate.of(2026, 5, 1));

		assertEquals(1, payrolls.findByTenantDepartmentAndMonth(
				"payroll-tenant", 10L, "Engineering", 2026, 5).size());
		assertEquals(1, users.countEmployeesByTenantCompany("payroll-tenant", 10L));
	}

	@Test
	@Transactional
	void attendanceCorrectionPersistsRequestedActionAndFindsPendingDuplicate() {
		User employee = saveEmployee("correction@example.invalid", "correction-tenant", 30L);
		CorrectionRequest request = new CorrectionRequest();
		request.setUserId(employee.getId());
		request.setDate(LocalDate.of(2026, 6, 10));
		request.setReason("I worked a half day");
		request.setRequestedAction("mark_half_day");
		request.setStatus(CorrectionRequest.CorrectionStatus.PENDING);
		corrections.saveAndFlush(request);

		assertTrue(corrections.existsByUserIdAndDateAndStatus(employee.getId(),
				LocalDate.of(2026, 6, 10), CorrectionRequest.CorrectionStatus.PENDING));
		assertEquals("mark_half_day", corrections.findById(request.getId()).orElseThrow().getRequestedAction());
	}

	private User saveEmployee(String email, String tenantCode, Long companyId) {
		User user = new User();
		user.setEmail(email);
		user.setPassword("test-only-hash");
		user.setRole(User.Role.EMPLOYEE);
		user.setTenantCode(tenantCode);
		user.setCompanyId(companyId);
		return users.saveAndFlush(user);
	}

	private void saveAttendance(Long employeeId, LocalDate date) {
		AttendanceSession session = new AttendanceSession(employeeId);
		session.setStartTime(date.atTime(9, 0));
		session.setStatus(AttendanceSession.AttendanceStatus.PRESENT);
		attendanceSessions.saveAndFlush(session);
	}

	private void savePayroll(User employee, LocalDate month) {
		PayrollHistory payroll = new PayrollHistory();
		payroll.setUserId(employee.getId());
		payroll.setUserName(employee.getFullName() == null ? employee.getEmail() : employee.getFullName());
		payroll.setPayrollMonth(month);
		payroll.setNetSalary(java.math.BigDecimal.valueOf(1000));
		payrolls.saveAndFlush(payroll);
	}

}
