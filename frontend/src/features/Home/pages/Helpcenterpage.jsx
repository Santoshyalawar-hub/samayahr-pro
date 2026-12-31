import React from 'react';
import { Link } from 'react-router-dom';
import SiteFooter from "../components/SiteFooter.jsx";

const S = `
  @import url('https://fonts.googleapis.com/css2?family=Sora:wght@700;800;900&family=DM+Sans:wght@400;500;600&display=swap');
  *{font-family:'DM Sans',sans-serif}
  h1,h2,h3,.fd{font-family:'Sora',sans-serif}
  .cb{background:linear-gradient(135deg,#FF6B35,#FF5722);box-shadow:0 4px 20px rgba(255,107,53,.3);transition:all .2s;border:none;cursor:pointer}
  .cb:hover{transform:translateY(-2px);box-shadow:0 8px 28px rgba(255,107,53,.45)}
  .sl{display:inline-flex;align-items:center;gap:6px;font-size:11px;font-weight:700;letter-spacing:.12em;text-transform:uppercase;color:#FF6B35;background:rgba(255,107,53,.08);border:1px solid rgba(255,107,53,.2);padding:5px 14px;border-radius:999px}
  .gcard{background:#fff;border:1px solid #f0f0f0;border-radius:20px;padding:28px;transition:all .25s}
  .gcard:hover{border-color:#FFD4C2;box-shadow:0 8px 32px rgba(255,107,53,.08);transform:translateY(-3px)}
  .grid3{display:grid;grid-template-columns:repeat(auto-fill,minmax(280px,1fr));gap:20px}
`;

export default function HelpCenterPage() {
  return (
    <div style={{minHeight:'100vh',background:'#f7f8fa'}}>
      <style>{S}</style>

      {/* ── Navbar ── */}
      <header style={{background:'#fff',borderBottom:'1px solid #f0f0f0',position:'sticky',top:0,zIndex:100,boxShadow:'0 1px 8px rgba(0,0,0,.04)'}}>
        <nav style={{maxWidth:1200,margin:'0 auto',padding:'0 24px',height:64,display:'flex',alignItems:'center',justifyContent:'space-between'}}>
          <Link to="/" style={{fontFamily:'sora,sans-serif',fontWeight:900,fontSize:20,color:'#0d1f2d',textDecoration:'none'}}>
            Samaya<span style={{color:'#ff6b35'}}>HR</span>
          </Link>
          <div style={{display:'flex',gap:12,alignItems:'center'}}>
            <Link to="/" style={{fontSize:13,fontWeight:600,color:'#6b7280',textDecoration:'none'}}>← Back To Home</Link>
            <Link to="/login" style={{fontSize:13,fontWeight:600,color:'#6b7280',textDecoration:'none'}}>Sign In</Link>
            <Link to="/solutions/bookdemo" className="cb" style={{color:'#fff',fontWeight:700,fontSize:13,padding:'9px 20px',borderRadius:12,textDecoration:'none'}}>Book Demo</Link>
          </div>
        </nav>
      </header>

      {/* ── Hero ── */}
      <section style={{background:'linear-gradient(160deg,#fff 0%,#fff8f5 100%)',padding:'72px 24px',textAlign:'center'}}>
        <div style={{maxWidth:700,margin:'0 auto'}}>
          <span className="sl" style={{marginBottom:20,display:'inline-flex'}}>💡 Help & Support</span>
          <h1 className="fd" style={{fontSize:'clamp(2rem,5vw,3rem)',fontWeight:900,color:'#0d1f2d',lineHeight:1.12,marginBottom:20,marginTop:16}}
            dangerouslySetInnerHTML={{ __html: `We're here.<br />Not just in the chatbot.` }} />
          <p style={{fontSize:17,color:'#6b7280',lineHeight:1.75,marginBottom:32,maxWidth:560,margin:'0 auto 32px'}}>Real Humans, Fast Responses. Search Thousands Of Help Articles Or Connect Directly With Our Support Team — Available On Chat, Email, And Phone.</p>
          <div style={{display:'flex',gap:12,justifyContent:'center',flexWrap:'wrap'}}>
            <Link to="/signup" className="cb" style={{color:'#fff',fontWeight:700,fontSize:14,padding:'12px 28px',borderRadius:12,textDecoration:'none'}}>
              Get Started Free →
            </Link>
            <Link to="/solutions/bookdemo" style={{fontWeight:700,fontSize:14,padding:'12px 28px',borderRadius:12,textDecoration:'none',border:'2px solid #e5e7eb',color:'#0d1f2d',background:'#fff',transition:'all .2s'}}>
              Book a Demo
            </Link>
          </div>
        </div>
      </section>

      {/* ── Feature Cards ── */}
      <section style={{maxWidth:1100,margin:'0 auto',padding:'72px 24px'}}>
        <div style={{textAlign:'center',marginBottom:48}}>
          <span className="sl" style={{marginBottom:12,display:'inline-flex'}}>🎯 Key Capabilities</span>
          <h2 className="fd" style={{fontSize:'clamp(1.5rem,3vw,2rem)',fontWeight:900,color:'#0d1f2d',marginTop:12}}>
            Built to make your HR team faster
          </h2>
        </div>
        <div className="grid3">
          <div className="gcard" key="Live chat support">
            <div style={{fontSize:28,marginBottom:12}}>💬</div>
            <h3 className="fd" style={{fontSize:16,fontWeight:800,color:'#0d1f2d',marginBottom:6}}>Live Chat Support</h3>
            <p style={{fontSize:13,color:'#6b7280',lineHeight:1.7}}>Connect With A Real Support Agent In Under 2 Minutes.</p>
          </div>
          <div className="gcard" key="Email support">
            <div style={{fontSize:28,marginBottom:12}}>📧</div>
            <h3 className="fd" style={{fontSize:16,fontWeight:800,color:'#0d1f2d',marginBottom:6}}>Email Support</h3>
            <p style={{fontSize:13,color:'#6b7280',lineHeight:1.7}}>Detailed Queries Answered Within 4 Business Hours.</p>
          </div>
          <div className="gcard" key="Phone support">
            <div style={{fontSize:28,marginBottom:12}}>📞</div>
            <h3 className="fd" style={{fontSize:16,fontWeight:800,color:'#0d1f2d',marginBottom:6}}>Phone Support</h3>
            <p style={{fontSize:13,color:'#6b7280',lineHeight:1.7}}>Dedicated Phone Line For Growth And Enterprise Customers.</p>
          </div>
          <div className="gcard" key="Help articles">
            <div style={{fontSize:28,marginBottom:12}}>🔍</div>
            <h3 className="fd" style={{fontSize:16,fontWeight:800,color:'#0d1f2d',marginBottom:6}}>Help Articles</h3>
            <p style={{fontSize:13,color:'#6b7280',lineHeight:1.7}}>1,000+ Searchable Articles Covering Every SamayaHR Feature.</p>
          </div>
          <div className="gcard" key="Video walkthroughs">
            <div style={{fontSize:28,marginBottom:12}}>🎥</div>
            <h3 className="fd" style={{fontSize:16,fontWeight:800,color:'#0d1f2d',marginBottom:6}}>Video Walkthroughs</h3>
            <p style={{fontSize:13,color:'#6b7280',lineHeight:1.7}}>Step-By-Step Videos For Every Common Task In The Platform.</p>
          </div>
          <div className="gcard" key="Status page">
            <div style={{fontSize:28,marginBottom:12}}>🔔</div>
            <h3 className="fd" style={{fontSize:16,fontWeight:800,color:'#0d1f2d',marginBottom:6}}>Status Page</h3>
            <p style={{fontSize:13,color:'#6b7280',lineHeight:1.7}}>Real-Time Uptime Monitoring And Incident Updates.</p>
          </div>
        </div>
      </section>

      {/* ── CTA Banner ── */}
      <section style={{background:'linear-gradient(135deg,#0d1f2d 0%,#162639 100%)',padding:'72px 24px',textAlign:'center'}}>
        <h2 className="fd" style={{fontSize:'clamp(1.5rem,3vw,2rem)',fontWeight:900,color:'#fff',marginBottom:12}}>
          Ready to see it in action?
        </h2>
        <p style={{color:'#9ca3af',marginBottom:28,fontSize:15}}>Free For Your First 10 Employees. No Credit Card. No Lock-In.</p>
        <div style={{display:'flex',gap:12,justifyContent:'center',flexWrap:'wrap'}}>
          <Link to="/signup" className="cb" style={{color:'#fff',fontWeight:700,fontSize:14,padding:'13px 32px',borderRadius:12,textDecoration:'none'}}>
            Start Free Today →
          </Link>
          <Link to="/" style={{fontWeight:700,fontSize:14,padding:'13px 32px',borderRadius:12,textDecoration:'none',border:'2px solid rgba(255,255,255,.15)',color:'#fff',background:'transparent'}}>
            ← Back to Home
          </Link>
        </div>
      </section>

      {/* ── Footer ── */}
      <SiteFooter />
    </div>
  );
}