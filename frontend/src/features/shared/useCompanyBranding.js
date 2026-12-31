import { useEffect, useState } from "react";
import api from "@/lib/apiClient";

const TENANT_KEY = "tenantCode";
const BRAND_TENANT_KEY = "companyBrandTenantCode";
const NAME_KEY = "companyName";
const LOGO_KEY = "companyLogoUrl";

function currentTenant() {
  return (localStorage.getItem(TENANT_KEY) || "").trim();
}

function initialsFor(name) {
  const words = String(name || "").trim().split(/\s+/).filter(Boolean);
  return words.slice(0, 2).map(word => word[0]).join("").toUpperCase() || "C";
}

export function useCompanyBranding() {
  const tenantCode = currentTenant();
  const cacheMatchesTenant = localStorage.getItem(BRAND_TENANT_KEY) === tenantCode && Boolean(tenantCode);
  const [branding, setBranding] = useState(() => ({
    companyName: cacheMatchesTenant ? (localStorage.getItem(NAME_KEY) || "Your company") : "Your company",
    logoUrl: cacheMatchesTenant ? (localStorage.getItem(LOGO_KEY) || "") : "",
  }));

  useEffect(() => {
    let active = true;
    const matches = localStorage.getItem(BRAND_TENANT_KEY) === tenantCode && Boolean(tenantCode);
    setBranding({
      companyName: matches ? (localStorage.getItem(NAME_KEY) || "Your company") : "Your company",
      logoUrl: matches ? (localStorage.getItem(LOGO_KEY) || "") : "",
    });
    if (!tenantCode) return () => { active = false; };

    api.get("/api/tenant/branding").then(({ data }) => {
      if (!active) return;
      const source = data?.data ?? data ?? {};
      const companyName = String(source.name || source.displayName || localStorage.getItem(NAME_KEY) || "Your company").trim();
      const logoUrl = source.logoUrl || "";
      localStorage.setItem(BRAND_TENANT_KEY, tenantCode);
      localStorage.setItem(NAME_KEY, companyName);
      if (logoUrl) localStorage.setItem(LOGO_KEY, logoUrl);
      else localStorage.removeItem(LOGO_KEY);
      setBranding({ companyName, logoUrl });
      window.dispatchEvent(new CustomEvent("company-branding-updated", { detail: { tenantCode, companyName, logoUrl } }));
    }).catch(() => {});

    const onBranding = event => {
      if (event.detail?.tenantCode !== tenantCode) return;
      setBranding({ companyName: event.detail.companyName || "Your company", logoUrl: event.detail.logoUrl || "" });
    };
    const onStorage = event => {
      if (![NAME_KEY, LOGO_KEY, BRAND_TENANT_KEY].includes(event.key)) return;
      if (localStorage.getItem(BRAND_TENANT_KEY) !== tenantCode) {
        setBranding({ companyName: "Your company", logoUrl: "" });
        return;
      }
      setBranding({ companyName: localStorage.getItem(NAME_KEY) || "Your company", logoUrl: localStorage.getItem(LOGO_KEY) || "" });
    };
    window.addEventListener("company-branding-updated", onBranding);
    window.addEventListener("storage", onStorage);
    return () => {
      active = false;
      window.removeEventListener("company-branding-updated", onBranding);
      window.removeEventListener("storage", onStorage);
    };
  }, [tenantCode]);

  return { ...branding, initials: initialsFor(branding.companyName), tenantCode };
}

export function resetCompanyBranding() {
  localStorage.removeItem(BRAND_TENANT_KEY);
  localStorage.removeItem(NAME_KEY);
  localStorage.removeItem(LOGO_KEY);
  window.dispatchEvent(new CustomEvent("company-branding-updated", { detail: { tenantCode: "", companyName: "Your company", logoUrl: "" } }));
}
