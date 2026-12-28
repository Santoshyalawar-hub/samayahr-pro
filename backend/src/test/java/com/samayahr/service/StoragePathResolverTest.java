package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class StoragePathResolverTest {
    private final StoragePathResolver resolver = new StoragePathResolver();

    @Test
    void resolvesCompanyFoldersFromStableCompanyId() {
        assertEquals("samayahr/companies/company_101/employees/profiles",
                resolver.companyFolder(101L, StoragePathResolver.Category.EMPLOYEE_PROFILE));
        assertEquals("samayahr/companies/company_102/payroll/payslips",
                resolver.companyFolder(102L, StoragePathResolver.Category.PAYSLIP));
    }

    @Test
    void rejectsMissingCompanyAndCategory() {
        assertThrows(IllegalArgumentException.class,
                () -> resolver.companyFolder(null, StoragePathResolver.Category.OTHER));
        assertThrows(IllegalArgumentException.class,
                () -> resolver.companyFolder(1L, null));
    }
}
