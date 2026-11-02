import { Header } from "../../components/header";
import { AuthGate } from "../../components/auth-provider";
import { PortalNav } from "../../components/app-ui";
export default function AdminLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <>
      <Header />
      <AuthGate roles={["ADMIN"]}>
        <div className="portal-layout">
          <PortalNav admin />
          <main id="noi-dung-chinh" tabIndex={-1} className="portal-main">{children}</main>
        </div>
      </AuthGate>
    </>
  );
}
