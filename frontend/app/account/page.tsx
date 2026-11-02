"use client";
import { Header } from "../../components/header";
import { AuthGate, useAuth } from "../../components/auth-provider";
import Link from "next/link";
export default function Account() {
  const { user } = useAuth();
  return (
    <>
      <Header />
      <AuthGate>
        <main id="noi-dung-chinh" tabIndex={-1} className="container account-page">
          <span className="eyebrow">THÔNG TIN CỦA BẠN</span>
          <h1>Tài khoản StayNest</h1>
          <section className="surface-card">
            <div className="user-avatar">{user?.fullName.charAt(0)}</div>
            <h2>{user?.fullName}</h2>
            <p>{user?.email}</p>
            <p>Mã tài khoản: #{user?.id}</p>
            <p>Quyền truy cập: {user?.role}</p>
            <Link className="blue-button" href="/bookings">
              Xem đơn của tôi
            </Link>
          </section>
        </main>
      </AuthGate>
    </>
  );
}
