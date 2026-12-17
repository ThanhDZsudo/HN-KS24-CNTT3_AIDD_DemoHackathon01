import { useCallback, useEffect, useState } from "react";

const INITIAL_FORM = {
  petName: "",
  ownerName: "",
  kennelType: "SMALL",
  checkInDate: "2026-12-24",
  nights: 2,
};

function readInitialQuery() {
  const params = new URLSearchParams(window.location.search);
  return {
    petName: params.get("petName") || "",
    status: params.get("status") || "",
    reportDate: params.get("reportDate") || "2026-12-26",
  };
}

function syncUrlQuery(petName, status, reportDate) {
  const params = new URLSearchParams();
  if (petName) params.set("petName", petName);
  if (status) params.set("status", status);
  if (reportDate && reportDate !== "2026-12-26") params.set("reportDate", reportDate);
  const qs = params.toString();
  const nextUrl = `${window.location.pathname}${qs ? `?${qs}` : ""}`;
  window.history.replaceState(null, "", nextUrl);
}

function formatVnd(amount) {
  if (amount === null || amount === undefined) {
    return "-";
  }
  return `${Number(amount).toLocaleString("vi-VN")} VND`;
}

async function requestJson(url, options = {}) {
  const response = await fetch(url, options);
  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = { error: text };
    }
  }
  if (!response.ok) {
    const message = (data && data.error) || `HTTP ${response.status}`;
    throw new Error(message);
  }
  return data;
}

export default function App() {
  const initialQuery = readInitialQuery();
  const [today, setToday] = useState("...");
  const [stays, setStays] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [petNameFilter, setPetNameFilter] = useState(initialQuery.petName);
  const [statusFilter, setStatusFilter] = useState(initialQuery.status);
  const [appliedFilters, setAppliedFilters] = useState({
    petName: initialQuery.petName,
    status: initialQuery.status,
  });
  const [reportDate, setReportDate] = useState(initialQuery.reportDate);
  const [report, setReport] = useState(null);
  const [banner, setBanner] = useState(null);
  const [busy, setBusy] = useState(false);

  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [rescheduleNewDate, setRescheduleNewDate] = useState("");
  const [completeTarget, setCompleteTarget] = useState(null);
  const [loyaltyCode, setLoyaltyCode] = useState("");
  const [historyModal, setHistoryModal] = useState(null);

  const loadStays = useCallback(async (petName, status) => {
    const params = new URLSearchParams();
    if (petName) params.set("petName", petName);
    if (status) params.set("status", status);
    const qs = params.toString();
    const data = await requestJson(`/api/stays${qs ? `?${qs}` : ""}`);
    setStays(data);
  }, []);

  const loadReport = useCallback(async (dateValue) => {
    const data = await requestJson(`/api/reports/daily?date=${encodeURIComponent(dateValue)}`);
    setReport(data);
  }, []);

  const refreshAfterMutation = useCallback(async () => {
    await loadStays(appliedFilters.petName, appliedFilters.status);
    try {
      await loadReport(reportDate);
    } catch (err) {
      setReport(null);
      setBanner({ type: "err", text: `Lỗi tải báo cáo ngày: ${err.message}` });
    }
  }, [appliedFilters, loadReport, loadStays, reportDate]);

  useEffect(() => {
    let active = true;
    async function initialize() {
      try {
        const health = await requestJson("/api/health");
        if (!active) return;
        setToday(health.today || "2026-12-20");
      } catch {
        if (active) {
          setBanner({ type: "err", text: "Chưa kết nối được Backend tại cổng 8080." });
        }
        return;
      }

      try {
        await loadStays(initialQuery.petName, initialQuery.status);
        await loadReport(initialQuery.reportDate);
      } catch (err) {
        if (active) {
          setBanner({ type: "err", text: err.message });
        }
      }
    }
    initialize();
    return () => {
      active = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function handleCreateStay(e) {
    e.preventDefault();
    if (busy) return;
    setBusy(true);
    try {
      const created = await requestJson("/api/stays", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          petName: form.petName,
          ownerName: form.ownerName,
          kennelType: form.kennelType,
          checkInDate: form.checkInDate,
          nights: Number(form.nights),
        }),
      });
      setBanner({
        type: "ok",
        text: `Đã tạo đơn #${created.id} (${created.petName}) – Tổng tiền: ${formatVnd(created.totalPrice)}.`,
      });
      setForm(INITIAL_FORM);
      await refreshAfterMutation();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setBusy(false);
    }
  }

  async function handleFilterSubmit(e) {
    e.preventDefault();
    if (busy) return;
    setBusy(true);
    try {
      await loadStays(petNameFilter, statusFilter);
      setAppliedFilters({ petName: petNameFilter, status: statusFilter });
      syncUrlQuery(petNameFilter, statusFilter, reportDate);
      setBanner(null);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setBusy(false);
    }
  }

  async function handleResetFilters() {
    if (busy) return;
    setBusy(true);
    setPetNameFilter("");
    setStatusFilter("");
    try {
      await loadStays("", "");
      setAppliedFilters({ petName: "", status: "" });
      syncUrlQuery("", "", reportDate);
      setBanner(null);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setBusy(false);
    }
  }

  async function handleCancelStay(stay) {
    if (busy) return;
    setBusy(true);
    try {
      const updated = await requestJson(`/api/stays/${stay.id}/cancel`, { method: "POST" });
      setBanner({ type: "ok", text: `Đã huỷ đơn #${updated.id} (${updated.petName}).` });
      if (rescheduleTarget?.id === stay.id) setRescheduleTarget(null);
      if (completeTarget?.id === stay.id) setCompleteTarget(null);
      await refreshAfterMutation();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setBusy(false);
    }
  }

  function openReschedule(stay) {
    setCompleteTarget(null);
    setRescheduleTarget(stay);
    setRescheduleNewDate(stay.checkInDate);
  }

  async function handleRescheduleSubmit(e) {
    e.preventDefault();
    if (!rescheduleTarget || busy) return;
    setBusy(true);
    try {
      const res = await requestJson(`/api/stays/${rescheduleTarget.id}/reschedule`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ newDate: rescheduleNewDate }),
      });
      setBanner({
        type: "ok",
        text: `Đã đổi lịch đơn #${res.stay.id} sang ${res.stay.checkInDate}. Phí lần đổi này: ${formatVnd(res.fee)}.`,
      });
      setRescheduleTarget(null);
      setHistoryModal({ stay: res.stay, history: res.history });
      await refreshAfterMutation();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setBusy(false);
    }
  }

  async function handleViewHistory(stay) {
    try {
      const history = await requestJson(`/api/stays/${stay.id}/history`);
      setHistoryModal({ stay, history });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openComplete(stay) {
    setRescheduleTarget(null);
    setCompleteTarget(stay);
    setLoyaltyCode("");
  }

  async function handleCompleteSubmit(e) {
    e.preventDefault();
    if (!completeTarget || busy) return;
    setBusy(true);
    try {
      const updated = await requestJson(`/api/stays/${completeTarget.id}/complete`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ loyaltyCode }),
      });
      setBanner({
        type: "ok",
        text: `Đã hoàn tất đơn #${updated.id} (${updated.petName}). Giảm giá: ${formatVnd(updated.discount)}, Thực thu: ${formatVnd(updated.finalAmount)}.`,
      });
      setCompleteTarget(null);
      setLoyaltyCode("");
      await refreshAfterMutation();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setBusy(false);
    }
  }

  async function handleReportSubmit(e) {
    e.preventDefault();
    if (busy) return;
    setBusy(true);
    try {
      await loadReport(reportDate);
      syncUrlQuery(appliedFilters.petName, appliedFilters.status, reportDate);
    } catch (err) {
      setReport(null);
      setBanner({ type: "err", text: err.message });
    } finally {
      setBusy(false);
    }
  }

  return (
    <div>
      <h1>PawCare - Quản lý lịch lưu trú thú cưng</h1>
      <div className="meta">Ngày hệ thống (TODAY): {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn lưu trú mới</h3>
        <form className="form-grid" onSubmit={handleCreateStay}>
          <input
            placeholder="Tên thú cưng"
            value={form.petName}
            onChange={(e) => setForm({ ...form, petName: e.target.value })}
            required
          />
          <input
            placeholder="Tên chủ nuôi"
            value={form.ownerName}
            onChange={(e) => setForm({ ...form, ownerName: e.target.value })}
            required
          />
          <select
            value={form.kennelType}
            onChange={(e) => setForm({ ...form, kennelType: e.target.value })}
          >
            <option value="SMALL">Chuồng SMALL (200.000/đêm)</option>
            <option value="LARGE">Chuồng LARGE (250.000/đêm)</option>
          </select>
          <input
            type="date"
            value={form.checkInDate}
            onChange={(e) => setForm({ ...form, checkInDate: e.target.value })}
            required
          />
          <input
            type="number"
            min="1"
            max="30"
            value={form.nights}
            onChange={(e) => setForm({ ...form, nights: e.target.value })}
            required
          />
          <button type="submit" disabled={busy}>Đặt lịch</button>
        </form>
      </div>

      <div className="card">
        <h3>Danh sách đơn lưu trú</h3>
        <form className="filter-row" onSubmit={handleFilterSubmit}>
          <input
            placeholder="Tìm theo tên thú cưng..."
            value={petNameFilter}
            onChange={(e) => setPetNameFilter(e.target.value)}
          />
          <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            <option value="BOOKED">BOOKED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="COMPLETED">COMPLETED</option>
          </select>
          <button type="submit" disabled={busy}>Lọc</button>
          <button type="button" className="secondary" disabled={busy} onClick={handleResetFilters}>
            Đặt lại
          </button>
        </form>

        <table>
          <thead>
            <tr>
              <th>ID</th>
              <th>Thú cưng</th>
              <th>Chủ nuôi</th>
              <th>Chuồng</th>
              <th>Ngày nhận</th>
              <th>Số đêm</th>
              <th>Tổng tiền</th>
              <th>Phí đổi</th>
              <th>Số lần đổi</th>
              <th>Thanh toán</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {stays.length === 0 ? (
              <tr>
                <td colSpan="12">Không có đơn lưu trú phù hợp.</td>
              </tr>
            ) : (
              stays.map((stay) => (
                <tr key={stay.id}>
                  <td>{stay.id}</td>
                  <td>{stay.petName}</td>
                  <td>{stay.ownerName}</td>
                  <td>{stay.kennelType}</td>
                  <td>{stay.checkInDate}</td>
                  <td>{stay.nights}</td>
                  <td>{formatVnd(stay.totalPrice)}</td>
                  <td>{formatVnd(stay.totalFee || 0)}</td>
                  <td>{stay.rescheduleCount || 0}</td>
                  <td>
                    {stay.status === "COMPLETED"
                      ? `${formatVnd(stay.finalAmount)}${stay.discount > 0 ? ` (-${formatVnd(stay.discount)})` : ""}`
                      : "-"}
                  </td>
                  <td>
                    <span className={`badge badge-${stay.status.toLowerCase()}`}>{stay.status}</span>
                  </td>
                  <td className="actions-cell">
                    {stay.status === "BOOKED" && (
                      <>
                        <button type="button" className="secondary" disabled={busy} onClick={() => openReschedule(stay)}>
                          Đổi lịch
                        </button>
                        <button type="button" className="secondary" disabled={busy} onClick={() => openComplete(stay)}>
                          Hoàn tất
                        </button>
                        <button type="button" disabled={busy} onClick={() => handleCancelStay(stay)}>
                          Huỷ
                        </button>
                      </>
                    )}
                    <button type="button" className="secondary" onClick={() => handleViewHistory(stay)}>
                      Lịch sử
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {rescheduleTarget && (
        <div className="card">
          <h3>
            Đổi ngày nhận chuồng cho đơn #{rescheduleTarget.id} ({rescheduleTarget.petName})
          </h3>
          <div className="meta">
            Ngày hiện tại: {rescheduleTarget.checkInDate} | Đã đổi: {rescheduleTarget.rescheduleCount}/2 lần
          </div>
          <form className="filter-row" onSubmit={handleRescheduleSubmit}>
            <input
              type="date"
              value={rescheduleNewDate}
              onChange={(e) => setRescheduleNewDate(e.target.value)}
              required
            />
            <button type="submit" disabled={busy}>Xác nhận đổi lịch</button>
            <button type="button" className="secondary" onClick={() => setRescheduleTarget(null)}>
              Đóng
            </button>
          </form>
        </div>
      )}

      {completeTarget && (
        <div className="card">
          <h3>
            Hoàn tất đơn #{completeTarget.id} ({completeTarget.petName})
          </h3>
          <div className="meta">
            Tiền lưu trú: {formatVnd(completeTarget.totalPrice)} | Phí đổi: {formatVnd(completeTarget.totalFee)} | Số đêm:{" "}
            {completeTarget.nights}
          </div>
          <form className="filter-row" onSubmit={handleCompleteSubmit}>
            <input
              placeholder="Mã ưu đãi (VD: PAW10, để trống nếu không có)"
              value={loyaltyCode}
              onChange={(e) => setLoyaltyCode(e.target.value)}
            />
            <button type="submit" disabled={busy}>Chốt thanh toán</button>
            <button type="button" className="secondary" onClick={() => setCompleteTarget(null)}>
              Đóng
            </button>
          </form>
        </div>
      )}

      {historyModal && (
        <div className="card">
          <div className="history-header">
            <h3>
              Lịch sử đổi lịch đơn #{historyModal.stay.id} ({historyModal.stay.petName})
            </h3>
            <button type="button" className="secondary" onClick={() => setHistoryModal(null)}>
              Đóng
            </button>
          </div>
          {historyModal.history.length === 0 ? (
            <p>Đơn này chưa có lịch sử đổi ngày nhận chuồng.</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th>
                  <th>Ngày cũ</th>
                  <th>Ngày mới</th>
                  <th>Báo trước</th>
                  <th>Phí đổi</th>
                  <th>Ngày thực hiện</th>
                </tr>
              </thead>
              <tbody>
                {historyModal.history.map((item, idx) => (
                  <tr key={item.id || idx}>
                    <td>{idx + 1}</td>
                    <td>{item.oldDate}</td>
                    <td>{item.newDate}</td>
                    <td>{item.daysBefore} ngày</td>
                    <td>{formatVnd(item.fee)}</td>
                    <td>{item.rescheduledAt}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <h3>Báo cáo công suất và doanh thu theo ngày</h3>
        <form className="filter-row" onSubmit={handleReportSubmit}>
          <input type="date" value={reportDate} onChange={(e) => setReportDate(e.target.value)} />
          <button type="submit" disabled={busy}>Xem báo cáo</button>
        </form>

        {report && (
          <div className="report-grid">
            <div className="report-box">
              <strong>Công suất ngày {report.date}</strong>
              <div>
                Chuồng SMALL: {report.small.used}/{report.small.capacity} đã dùng (còn trống {report.small.available})
              </div>
              <div>
                Chuồng LARGE: {report.large.used}/{report.large.capacity} đã dùng (còn trống {report.large.available})
              </div>
            </div>
            <div className="report-box">
              <strong>Doanh thu đơn COMPLETED (check-in {report.date})</strong>
              <div>Số đơn hoàn tất: {report.completedCount}</div>
              <div>Doanh thu gốc: {formatVnd(report.originalRevenue)}</div>
              <div>Tổng phí đổi lịch: {formatVnd(report.totalRescheduleFee)}</div>
              <div>Tổng giảm giá: {formatVnd(report.totalDiscount)}</div>
              <div>Doanh thu thực thu: {formatVnd(report.actualRevenue)}</div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
