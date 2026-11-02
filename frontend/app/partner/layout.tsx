import { AuthGate } from "../../components/auth-provider";
import { Header } from "../../components/header";
import { PortalNav } from "../../components/app-ui";
export default function PartnerLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <>
      <Header />
      <AuthGate roles={["PARTNER", "ADMIN"]}>
        <div className="portal-layout">
          <PortalNav />
          <main id="noi-dung-chinh" tabIndex={-1} className="portal-main">{children}</main>
        </div>
      </AuthGate>
    </>
  );
}
