import Image from "next/image";
import type { Metadata } from "next";
import Link from "next/link";
import {
  Mail,
  LockKeyhole,
  ShieldCheck,
  ArrowRight,
} from "lucide-react";

export const metadata: Metadata = {
  title: "Đăng nhập",
  description: "Đăng nhập vào cổng quản trị ORALAI.",
};

export default function LoginPage() {
  return (
    <main className="relative flex min-h-screen items-center justify-center overflow-hidden bg-[#F5F8FF] px-4 py-10">
       {/* Soft pastel technology background */}
<div
  aria-hidden="true"
  className="pointer-events-none absolute inset-0 z-0"
  style={{
    background: `
      radial-gradient(ellipse at 15% 20%, rgba(125, 211, 252, 0.30), transparent 38%),
      radial-gradient(ellipse at 85% 25%, rgba(196, 181, 253, 0.28), transparent 35%),
      radial-gradient(ellipse at 50% 90%, rgba(186, 230, 253, 0.35), transparent 42%),
      linear-gradient(135deg, #F8FCFF 0%, #EEF5FF 50%, #F8F5FF 100%)
    `,
  }}
/>

{/* Subtle decorative network */}
<div
  aria-hidden="true"
  className="pointer-events-none absolute inset-0 z-0 opacity-30"
  style={{
    backgroundImage: `
      radial-gradient(circle, #60A5FA 1.5px, transparent 2px),
      radial-gradient(circle, #A78BFA 1px, transparent 2px)
    `,
    backgroundSize: "90px 90px, 130px 130px",
    backgroundPosition: "0 0, 35px 45px",
  }}
/>

<div
  aria-hidden="true"
  className="pointer-events-none absolute inset-0 z-0 bg-slate-950/35"
/>
      <div className="relative z-10 w-full max-w-md">
        {/* Logo and heading */}
        <div className="mb-8 text-center">
          <div className="mx-auto mb-4 flex h-20 w-20 items-center justify-center rounded-2xl bg-white shadow-lg shadow-blue-200/60">
  <Image
    src="/images/logo/oralai-logo.svg"
    alt="ORALAI Logo"
    width={64}
    height={64}
    priority
  />
</div>

          <h1 className="text-3xl font-bold tracking-tight text-slate-900">
            ORALAI
          </h1>

          <p className="mt-2 text-sm text-slate-500">
            Intelligent Interview Management System
          </p>
        </div>

        {/* Login card */}
        <div className="rounded-2xl border border-white/70 bg-white/95 p-6 shadow-2xl shadow-blue-950/30 backdrop-blur-xl sm:p-8">
          <div className="mb-7">
            <h2 className="text-2xl font-bold text-slate-900">
              Đăng nhập
            </h2>

            <p className="mt-2 text-sm text-slate-500">
              Đăng nhập để truy cập cổng quản trị ORALAI.
            </p>
          </div>

          <form className="space-y-5">
            {/* Email */}
            <div>
              <label
                htmlFor="email"
                className="mb-2 block text-sm font-semibold text-slate-700"
              >
                Địa chỉ email
              </label>

              <div className="relative">
                <Mail
                  size={19}
                  className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400"
                />

                <input
                  id="email"
                  name="email"
                  type="email"
                  autoComplete="email"
                  placeholder="example@university.edu.vn"
                  className="w-full rounded-lg border border-slate-300 py-3 pl-11 pr-4 text-sm outline-none transition focus:border-blue-600 focus:ring-2 focus:ring-blue-100"
                />
              </div>
            </div>

            {/* Password */}
            <div>
              <label
                htmlFor="password"
                className="mb-2 block text-sm font-semibold text-slate-700"
              >
                Mật khẩu
              </label>

              <div className="relative">
                <LockKeyhole
                  size={19}
                  className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400"
                />

                <input
                  id="password"
                  name="password"
                  type="password"
                  autoComplete="current-password"
                  placeholder="Nhập mật khẩu"
                  className="w-full rounded-lg border border-slate-300 py-3 pl-11 pr-4 text-sm outline-none transition focus:border-blue-600 focus:ring-2 focus:ring-blue-100"
                />
              </div>
            </div>

            {/* Remember me */}
            <div className="flex items-center gap-2">
              <input
                id="remember"
                name="remember"
                type="checkbox"
                className="h-4 w-4 rounded border-slate-300 accent-[#243b64]"
              />

              <label
                htmlFor="remember"
                className="text-sm text-slate-600"
              >
                Ghi nhớ đăng nhập
              </label>
            </div>

            {/* Login button */}
            <button
              type="button"
              className="flex w-full items-center justify-center gap-2 rounded-lg bg-[#243b64] px-4 py-3 font-semibold text-white transition hover:bg-[#1b2e50] focus:outline-none focus:ring-2 focus:ring-blue-300 focus:ring-offset-2"
            >
              Đăng nhập
              <ArrowRight size={18} />
                        </button>
          </form>

          {/* Register link */}
          <div className="mt-5 text-center">
            <p className="text-sm text-slate-600">
              Chưa có tài khoản?{" "}
              <Link
                href="/register"
                className="font-semibold text-blue-700 transition hover:text-violet-600 hover:underline"
              >
                Đăng ký ngay
              </Link>
            </p>
          </div>

          {/* Security note */}
          <div className="mt-6 flex items-start gap-3 rounded-lg bg-slate-50 p-4">
            <ShieldCheck
              size={20}
              className="mt-0.5 shrink-0 text-emerald-600"
            />

            <p className="text-xs leading-5 text-slate-500">
              Hệ thống ORALAI hỗ trợ quản lý và đánh giá
              phỏng vấn chuyên ngành Kiểm thử phần mềm.
            </p>
          </div>
        </div>

        {/* Footer */}
        <p className="mt-6 text-center text-xs text-slate-400">
          © 2027 ORALAI. All rights reserved.
        </p>
      </div>
    </main>
  );
}
