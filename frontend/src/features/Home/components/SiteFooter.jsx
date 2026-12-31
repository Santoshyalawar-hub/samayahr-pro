import React from "react";
import { Link } from "react-router-dom";

const footerCss = `
  .site-footer-main{display:grid;grid-template-columns:1.4fr repeat(5,minmax(120px,1fr));gap:24px;padding:30px 0;border-bottom:1px solid rgba(255,255,255,.08)}
  .site-footer-brand{display:flex;align-items:center;gap:14px;min-width:0}
  .site-footer-tagline{font-size:12px;color:#9aa5b5;line-height:1.5;margin:0}
  .site-footer-group{display:flex;flex-direction:column;align-items:flex-start;gap:9px}
  .site-footer-heading{margin:0 0 2px;color:#fff;font-size:12px;font-weight:800;letter-spacing:.04em}
  .site-footer-link{font-size:12px;color:#a4afbf;text-decoration:none;transition:color .15s;overflow-wrap:anywhere}
  .site-footer-link:hover{color:#fff}
  .site-footer-demo{color:#ff8a60;font-weight:700}
  .site-footer-bottom{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;padding:13px 0 16px;color:#929eaf;font-size:12px}
  .site-footer-compact{justify-content:center;text-align:center;padding:20px 0;flex-direction:column;gap:6px}
  .site-footer-bottom p{margin:0;line-height:1.6}
  @media(max-width:900px){.site-footer-main{grid-template-columns:repeat(3,minmax(0,1fr))}}
  @media(max-width:560px){.site-footer-main{grid-template-columns:repeat(2,minmax(0,1fr));gap:22px 16px}.site-footer-brand{grid-column:1/-1}}
  @media(max-width:420px){.site-footer-brand{align-items:flex-start;flex-direction:column;gap:8px}.site-footer-bottom{align-items:flex-start;flex-direction:column}}
`;

const footerGroups = [
  { title: "Product", links: [["Features", "/features"], ["Attendance", "/features/attendance"], ["Payroll", "/features/payroll"], ["Employee directory", "/features/employee-dashboard"]] },
  { title: "Solutions", links: [["Startups", "/solutions/startups"], ["Growing teams", "/solutions/smb"], ["Enterprise", "/solutions/enterprise"], ["Healthcare", "/solutions/healthcare"]] },
  { title: "Resources", links: [["Documentation", "/docs"], ["Help center", "/help-center"], ["Academy", "/academy"], ["Product updates", "/changelog"]] },
  { title: "Company", links: [["Security", "/features/security"], ["Request a demo", "/demo", "site-footer-demo"], ["Contact", "mailto:contact@samayahr.in"]] },
  { title: "Contact & legal", links: [["contact@samayahr.in", "mailto:contact@samayahr.in"], ["support@samayahr.in", "mailto:support@samayahr.in"], ["Privacy and legal enquiries", "mailto:support@samayahr.in?subject=Privacy%20and%20legal%20enquiry"]] },
];

export default function SiteFooter({ variant = "compact" }) {
  const year = new Date().getFullYear();
  const full = variant === "full";

  return (
    <footer style={{ background: "linear-gradient(180deg,#09101f 0%,#060c18 100%)", color: "#8290a5" }}>
      <style>{footerCss}</style>
      <div style={{ maxWidth: 1600, margin: "0 auto", padding: full ? "0 clamp(16px, 4vw, 40px)" : "0 24px" }}>
        {full && (
          <div className="site-footer-main">
            <div className="site-footer-brand">
              <Link to="/" aria-label="SamayaHR Home" style={{ display: "inline-flex", flexShrink: 0 }}>
                <img src="/SamayaHR.png" alt="SamayaHR" style={{ height: 42, maxWidth: 160, objectFit: "contain", objectPosition: "left", mixBlendMode: "screen", display: "block" }} />
              </Link>
              <p className="site-footer-tagline">
                HR, made simpler for growing teams.
              </p>
            </div>
            {footerGroups.map(group => <nav className="site-footer-group" aria-label={group.title} key={group.title}>
              <h2 className="site-footer-heading">{group.title}</h2>
              {group.links.map(([label, href, className]) => href.startsWith("Mailto:")
                ? <a className={`site-footer-link ${className || ""}`} href={href} key={label}>{label}</a>
                : <Link className={`site-footer-link ${className || ""}`} to={href} key={label}>{label}</Link>)}
            </nav>)}
          </div>
        )}
        <div className={`site-footer-bottom${full ? "" : " site-footer-compact"}`}>
          <p>&copy; {year} SamayaHR. All rights reserved.</p>
          <p>
            SamayaHR is a SaaS product developed by{" "}
            <a
              href="https://www.linkedin.com/company/unseensamaya/"
              target="_blank"
              rel="noreferrer"
              style={{ color: "#c4ccd7", fontWeight: 600, textDecoration: "none" }}
            >
              UnseenSamaya
            </a>.
          </p>
        </div>
      </div>
    </footer>
  );
}
