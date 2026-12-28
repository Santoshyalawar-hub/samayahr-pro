import Sidebar from "../components/Sidebar.jsx";
import Navbar from "../components/Navbar.jsx";
import RoleAppLayout from "@/layout/RoleAppLayout";

export default function GlobalAdminLayout({ children, currentPage, navigateTo, onLogout, pageTitle }) {
  return <RoleAppLayout
    sidebar={<Sidebar currentPage={currentPage} navigateTo={navigateTo} onLogout={onLogout} />}
    topbar={<Navbar onLogout={onLogout} pageTitle={pageTitle} currentPage={currentPage} navigateTo={navigateTo} />}
  >{children}</RoleAppLayout>;
}
