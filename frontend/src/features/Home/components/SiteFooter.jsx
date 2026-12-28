import React from "react";
import { Link } from "react-router-dom";

const footerCss = `
  .site-footer-main{display:flex;align-items:center;justify-content:space-between;gap:24px;padding:22px 0;border-bottom:1px solid rgba(255,255,255,.08)}
  .site-footer-brand{display:flex;align-items:center;gap:14px;min-width:0}
  .site-footer-tagline{font-size:12px;color:#9aa5b5;line-height:1.5;margin:0}
  .site-footer-link{font-size:13px;color:#a4afbf;text-decoration:none;transition:color .15s;white-space:nowrap}
  .site-footer-link:hover{color:#fff}
  .site-footer-nav{display:flex;align-items:center;justify-content:flex-end;gap:22px;flex-wrap:wrap}
  .site-footer-demo{color:#ff8a60;font-weight:700}
  .site-footer-bottom{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;padding:13px 0 16px;color:#929eaf;font-size:12px}
  .site-footer-compact{justify-content:center;text-align:center;padding:20px 0;flex-direction:column;gap:6px}
  .site-footer-bottom p{margin:0;line-height:1.6}
  @media(max-width:700px){.site-footer-main{align-items:flex-start;flex-direction:column;gap:18px}.site-footer-nav{justify-content:flex-start;gap:12px 18px}}
  @media(max-width:420px){.site-footer-brand{align-items:flex-start;flex-direction:column;gap:8px}.site-footer-bottom{align-items:flex-start;flex-direction:column}}
`;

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
              <Link to="/" aria-label="SamayaHR home" style={{ display: "inline-flex", flexShrink: 0 }}>
                <img src="/SamayaHR.png" alt="SamayaHR" style={{ height: 42, maxWidth: 160, objectFit: "contain", objectPosition: "left", mixBlendMode: "screen", display: "block" }} />
              </Link>
              <p className="site-footer-tagline">
                HR, made simpler for growing teams.
              </p>
            </div>
            <nav className="site-footer-nav" aria-label="Footer links">
              <Link className="site-footer-link" to="/features">Features</Link>
              <Link className="site-footer-link site-footer-demo" to="/demo">Request a Demo</Link>
              <Link className="site-footer-link" to="/privacy">Privacy</Link>
              <Link className="site-footer-link" to="/terms">Terms</Link>
            </nav>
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
