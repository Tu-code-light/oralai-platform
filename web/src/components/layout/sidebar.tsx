
"use client";
import Image from "next/image";
import Link from "next/link";
import {
  LayoutDashboard,
  BookOpen,
  ClipboardList,
  SlidersHorizontal,
  CalendarDays,
  Monitor,
  BarChart3,
  X,
} from "lucide-react";

interface SidebarProps {
  onClose?: () => void;
}

const navigation = [
  {
    title: "Tổng quan",
    href: "/dashboard",
    icon: LayoutDashboard,
  },
  {
    title: "Quản lý môn học",
    href: "/subjects",
    icon: BookOpen,
  },
  {
    title: "Ngân hàng câu hỏi",
    href: "/questions",
    icon: ClipboardList,
  },
  {
    title: "Rubric đánh giá",
    href: "/rubrics",
    icon: SlidersHorizontal,
  },
  {
    title: "Lịch thi",
    href: "/exam-sessions",
    icon: CalendarDays,
  },
  {
    title: "Giám sát trực tiếp",
    href: "/live-monitor",
    icon: Monitor,
  },
  {
    title: "Kết quả",
    href: "/results",
    icon: BarChart3,
  },
];

export default function Sidebar({ onClose }: SidebarProps) {
  return (
    <aside className="flex h-full w-64 flex-col bg-[#172b4d] text-white">
      <div className="flex h-16 items-center justify-between border-b border-white/10 px-5">
        <Link
  href="/dashboard"
  className="flex items-center gap-3"
>
  <Image
    src="/images/logo/oralai-logo.svg"
    alt="ORALAI Logo"
    width={44}
    height={44}
    priority
  />

  <span className="text-xl font-bold tracking-wide text-white">
    ORALAI
  </span>
</Link>

        {onClose && (
          <button
            type="button"
            onClick={onClose}
            aria-label="Đóng menu"
            className="rounded-lg p-2 hover:bg-white/10"
          >
            <X size={20} />
          </button>
        )}
      </div>

      <div className="px-5 py-5">
        <p className="text-xs font-semibold uppercase tracking-wider text-slate-400">
          Workspace
        </p>
      </div>

      <nav className="flex-1 space-y-1 px-3">
        {navigation.map((item) => {
          const Icon = item.icon;

          return (
            <Link
              key={item.href}
              href={item.href}
              onClick={onClose}
              className="flex items-center gap-3 rounded-lg px-3 py-3 text-sm text-slate-300 transition-colors hover:bg-white/10 hover:text-white"
            >
              <Icon size={19} />
              <span>{item.title}</span>
            </Link>
          );
        })}
      </nav>

      <div className="border-t border-white/10 px-5 py-4">
        <p className="text-xs text-slate-400">
          ORALAI Management Portal
        </p>
        <p className="mt-1 text-xs text-slate-500">
          Version 1.0.0
        </p>
      </div>
    </aside>
  );
}
