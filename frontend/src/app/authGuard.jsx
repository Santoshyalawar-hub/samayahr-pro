export function clearSession() {
    [
      "token", "role", "userRole", "userId",
      "employeeName", "employeeId", "firstName", "userEmail", "companyLogoUrl",
      "tenantCode", "companyId", "companyName", "companyLogoUrl", "companyBrandTenantCode",
    ].forEach((k) => localStorage.removeItem(k));
    document.title = "SamayaHR | HR Management & Employee Management Software";
    document.querySelectorAll('link[rel~="icon"], link[rel="apple-touch-icon"]').forEach(link => { link.href = "/SamayaHRSidebar.png"; });
  }
  
  // ── GET ROLE ─────────────────────────────────────────────────────────────────
  export function getStoredRole() {
    return (localStorage.getItem("role") || "").toUpperCase().trim();
  }
  
  // ── VALIDATE TOKEN ───────────────────────────────────────────────────────────
  export function isTokenValid() {
    const raw = localStorage.getItem("token");
    if (!raw || !raw.startsWith("Bearer ")) return false;
  
    const safeDecode = (segment = "") => {
      const base = segment.replace(/-/g, "+").replace(/_/g, "/");
      const padded = base.padEnd(base.length + ((4 - (base.length % 4)) % 4), "=");
      return atob(padded);
    };
  
    try {
      const jwt = raw.split(" ")[1];
      const parts = jwt.split(".");
      if (parts.length < 2) return true; // opaque token, let backend validate
  
      const payload = JSON.parse(safeDecode(parts[1]));
      const nowSec = Math.floor(Date.now() / 1000);
      if (payload.exp && payload.exp < nowSec) {
        clearSession();
        return false;
      }
      return true;
    } catch (err) {
      console.warn("Token decode failed; treating token as opaque.", err);
      // Assume server will reject invalid/expired tokens on API calls.
      return true;
    }
  }
  
  // ── DEFAULT PAGE KEY PER ROLE ─────────────────────────────────────────────────
  // These are internal state keys — NEVER appear in the URL
  export function getRoleDefaultPage() {
    const role = getStoredRole();
    const map = {
      GLOBAL_ADMIN:  "ga_home",
      GLOBALADMIN:   "ga_home",
      SUPER_ADMIN:   "sa_home",
      SUPERADMIN:    "sa_home",
      COMPANY_ADMIN: "sa_home",
      COMPANYADMIN:  "sa_home",
      ADMIN:         "ad_home",
      EMPLOYEE:      "em_home",
    };
    return map[role] || null;
  }
