
import {
  Users,
  BookOpen,
  ClipboardList,
  CalendarCheck,
  TrendingUp,
  Clock,
} from "lucide-react";

const statistics = [
  {
    title: "Tổng thí sinh",
    value: "128",
    description: "Thí sinh trong hệ thống",
    icon: Users,
    color: "bg-blue-100 text-blue-700",
  },
  {
    title: "Môn học",
    value: "12",
    description: "Môn học đang quản lý",
    icon: BookOpen,
    color: "bg-violet-100 text-violet-700",
  },
  {
    title: "Câu hỏi",
    value: "356",
    description: "Câu hỏi trong ngân hàng",
    icon: ClipboardList,
    color: "bg-amber-100 text-amber-700",
  },
  {
    title: "Ca thi",
    value: "8",
    description: "Ca thi đã lên lịch",
    icon: CalendarCheck,
    color: "bg-emerald-100 text-emerald-700",
  },
];

export default function DashboardPage() {
  return (
    <div className="mx-auto max-w-7xl space-y-8">
      <section>
        <h1 className="text-2xl font-bold text-slate-900">
          Tổng quan hệ thống
        </h1>
        <p className="mt-2 text-sm text-slate-500">
          Chào mừng bạn đến với cổng quản trị ORALAI.
        </p>
      </section>

      <section className="grid gap-5 sm:grid-cols-2 xl:grid-cols-4">
        {statistics.map((item) => {
          const Icon = item.icon;

          return (
            <div
              key={item.title}
              className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm"
            >
              <div className="flex items-center justify-between">
                <div>
                  <p className="text-sm text-slate-500">
                    {item.title}
                  </p>
                  <p className="mt-2 text-3xl font-bold text-slate-900">
                    {item.value}
                  </p>
                </div>

                <div className={`rounded-xl p-3 ${item.color}`}>
                  <Icon size={24} />
                </div>
              </div>

              <p className="mt-4 text-xs text-slate-500">
                {item.description}
              </p>
            </div>
          );
        })}
      </section>

      <section className="grid gap-5 lg:grid-cols-3">
        <div className="rounded-xl border border-slate-200 bg-white p-6 lg:col-span-2">
          <div className="flex items-center gap-2">
            <TrendingUp size={20} className="text-blue-700" />
            <h2 className="font-semibold text-slate-900">
              Hoạt động hệ thống
            </h2>
          </div>

          <div className="flex min-h-52 flex-col items-center justify-center text-center">
            <Clock size={32} className="text-slate-300" />
            <p className="mt-3 font-medium text-slate-600">
              Chưa có dữ liệu hoạt động
            </p>
            <p className="mt-1 text-sm text-slate-400">
              Hoạt động sẽ được hiển thị khi hệ thống có dữ liệu.
            </p>
          </div>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-6">
          <h2 className="font-semibold text-slate-900">
            Trạng thái hệ thống
          </h2>

          <div className="mt-6 space-y-4 text-sm">
            <div className="flex items-center justify-between">
              <span className="text-slate-500">Giao diện Web</span>
              <span className="font-medium text-emerald-600">
                Đang phát triển
              </span>
            </div>

            <div className="flex items-center justify-between">
              <span className="text-slate-500">Backend API</span>
              <span className="text-slate-400">Chưa kết nối</span>
            </div>

            <div className="flex items-center justify-between">
              <span className="text-slate-500">AI Evaluation</span>
              <span className="text-slate-400">Chưa kết nối</span>
            </div>
          </div>
        </div>
      </section>
    </div>
  );
}
