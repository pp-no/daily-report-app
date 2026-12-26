import { useState, useEffect } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import axios from 'axios';
import apiClient from '../api/client';
import { useReports } from '../hooks/useReports';
import useIsMobile from '../hooks/useIsMobile';
import type { DailyReport, DailyReportRequest } from '../types/report';
import Layout from '../components/Layout';

/** 端末のローカル日付を YYYY-MM-DD 形式で返す（toISOString は UTC になるため使わない） */
const getTodayString = () => {
  const now = new Date();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${now.getFullYear()}-${month}-${day}`;
};

/** 日報作成・編集画面（idパラメータがあれば編集、なければ作成） */
const ReportFormPage = () => {
  const navigate = useNavigate();
  const { id } = useParams<{ id: string }>();
  const isEdit = !!id;
  const isMobile = useIsMobile();
  const { createReport, updateReport } = useReports();

  const [form, setForm] = useState<DailyReportRequest>({
    title: '',
    todayTasks: '',
    tomorrowTasks: '',
    impression: '',
    summary: '',
    reportDate: getTodayString(),
    isPublic: false,
  });
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [draftSaving, setDraftSaving] = useState(false);
  const [showDraftConfirm, setShowDraftConfirm] = useState(false);
  const [loading, setLoading] = useState(false);

  /**
   * 編集時：既存の日報データをAPIから取得してフォームに反映
   * idが変わるたびに再取得する
   */
  useEffect(() => {
    if (!isEdit) return;
    void (async () => {
      setLoading(true);
      try {
        const res = await apiClient.get<DailyReport>(`/api/reports/${id}`);
        const r = res.data;
        setForm({
          title: r.title,
          todayTasks: r.todayTasks,
          tomorrowTasks: r.tomorrowTasks,
          impression: r.impression ?? '',
          summary: r.summary ?? '',
          reportDate: r.reportDate,
          isPublic: r.isPublic,
        });
      } catch {
        setError('日報データの取得に失敗しました');
      } finally {
        setLoading(false);
      }
    })();
  }, [id, isEdit]);

  /**
   * フォーム送信：作成または更新を実行して一覧へ遷移
   */
  const handleSubmit = async (e: React.SyntheticEvent<HTMLFormElement>) => {
    e.preventDefault();
    setError(null);
    setSaving(true);
    try {
      if (isEdit) {
        await updateReport(Number(id), form);
      } else {
        await createReport(form);
      }
      navigate('/reports');
    } catch (error) {
      if (axios.isAxiosError(error) && error.response?.status === 409) {
        setError('この日付の日報はすでに存在します');
      } else {
        setError('保存に失敗しました');
      }
    } finally {
      setSaving(false);
    }
  };

  /** 下書き保存ボタン押下：公開済み編集時は確認ダイアログを出す */
  const handleDraftButtonClick = () => {
    if (isEdit && form.isPublic) {
      setShowDraftConfirm(true);
    } else {
      executeDraftSave();
    }
  };

  /** 下書き保存の実行 */
  const executeDraftSave = async () => {
    setShowDraftConfirm(false);
    setError(null);
    setDraftSaving(true);
    try {
      const draftForm = { ...form, isPublic: false };
      if (isEdit) {
        await updateReport(Number(id), draftForm);
      } else {
        await createReport(draftForm);
      }
      navigate('/reports');
    } catch (error) {
      if (axios.isAxiosError(error) && error.response?.status === 409) {
        setError('この日付の日報はすでに存在します');
      } else {
        setError('下書き保存に失敗しました');
      }
    } finally {
      setDraftSaving(false);
    }
  };

  if (loading)
    return (
      <Layout>
        <div style={{ padding: 32, color: '#64748b', fontSize: 14 }}>読み込み中...</div>
      </Layout>
    );

  // モバイル時は1カラム、デスクトップ時は2カラム
  const containerStyle: React.CSSProperties = {
    padding: isMobile ? '16px' : '32px 40px',
  };

  const formGridStyle: React.CSSProperties = {
    display: 'grid',
    gridTemplateColumns: isMobile ? '1fr' : '1fr 320px',
    gap: 24,
    alignItems: 'start',
  };

  return (
    <Layout>
      <div style={containerStyle}>
        {/* ページヘッダー */}
        <div style={S.header}>
          <div>
            <h1 style={S.title}>{isEdit ? '日報編集' : '日報作成'}</h1>
            <p style={S.subtitle}>
              {isEdit ? '日報の内容を更新しましょう' : '今日の業務内容を記録しましょう'}
            </p>
          </div>
          <div style={S.headerActions}>
            <button type="button" style={S.cancelButton} onClick={() => navigate('/reports')}>
              キャンセル
            </button>
            <button
              type="submit"
              form="report-form"
              style={S.saveButton}
              disabled={saving || draftSaving}
            >
              {saving ? '保存中...' : isEdit ? '更新する' : '日報を保存'}
            </button>
          </div>
        </div>

        {error && <div style={S.error}>{error}</div>}

        {/* 公開済み日報を下書きに戻す確認ダイアログ */}
        {showDraftConfirm && (
          <div style={S.overlay}>
            <div style={S.dialog}>
              <p style={S.dialogText}>公開済みの日報を非公開に戻しますか？</p>
              <div style={S.dialogActions}>
                <button
                  type="button"
                  style={S.cancelButton}
                  onClick={() => setShowDraftConfirm(false)}
                >
                  キャンセル
                </button>
                <button type="button" style={S.draftButton} onClick={executeDraftSave}>
                  非公開にして保存
                </button>
              </div>
            </div>
          </div>
        )}

        {/* フォームグリッド：デスクトップ2カラム / モバイル1カラム */}
        <form id="report-form" onSubmit={handleSubmit} style={formGridStyle}>
          {/* 左カラム：メイン入力 */}
          <div style={S.leftCol}>
            <div style={S.field}>
              <label style={S.label}>タイトル</label>
              <input
                type="text"
                value={form.title}
                onChange={(e) => setForm({ ...form, title: e.target.value })}
                placeholder="例：2026年5月30日の作業"
                style={S.input}
                required
              />
            </div>
            <div style={S.field}>
              <label style={S.label}>日付</label>
              <input
                type="date"
                value={form.reportDate}
                onChange={(e) => setForm({ ...form, reportDate: e.target.value })}
                style={S.input}
                required
              />
            </div>
            <div style={S.field}>
              <label style={S.label}>
                今日やったこと <span style={S.required}>*</span>
              </label>
              <textarea
                value={form.todayTasks}
                onChange={(e) => setForm({ ...form, todayTasks: e.target.value })}
                placeholder="今日取り組んだ作業内容を入力してください"
                rows={5}
                style={S.textarea}
                required
              />
            </div>
            <div style={S.field}>
              <label style={S.label}>
                明日やること <span style={S.required}>*</span>
              </label>
              <textarea
                value={form.tomorrowTasks}
                onChange={(e) => setForm({ ...form, tomorrowTasks: e.target.value })}
                placeholder="明日の作業予定を入力してください"
                rows={5}
                style={S.textarea}
                required
              />
            </div>
            <div style={S.field}>
              <label style={S.label}>所感（任意）</label>
              <textarea
                value={form.impression}
                onChange={(e) => setForm({ ...form, impression: e.target.value })}
                placeholder="今日の気づきや感想を入力してください"
                rows={3}
                style={S.textarea}
              />
            </div>
          </div>

          {/* 右カラム：まとめ・公開設定 */}
          <div style={S.rightCol}>
            <div style={S.sideCard}>
              <label style={S.label}>まとめ欄</label>
              <p style={S.sideNote}>メール通知に使用されます</p>
              <textarea
                value={form.summary}
                onChange={(e) => setForm({ ...form, summary: e.target.value })}
                placeholder="業務のまとめを入力してください..."
                rows={6}
                style={S.textarea}
              />
            </div>
            <div style={S.sideCard}>
              <label style={S.label}>公開設定</label>
              <p style={S.sideNote}>他のユーザーに日報を公開します</p>
              <label style={S.toggleLabel}>
                <input
                  type="checkbox"
                  checked={form.isPublic}
                  onChange={(e) => setForm({ ...form, isPublic: e.target.checked })}
                  style={{ marginRight: 8 }}
                />
                他のユーザーに公開する
              </label>
            </div>
            <button
              type="button"
              style={S.draftButton}
              onClick={handleDraftButtonClick}
              disabled={draftSaving || saving}
            >
              {draftSaving ? '保存中...' : '下書き保存'}
            </button>
          </div>
        </form>
      </div>
    </Layout>
  );
};

/** スタイル定義 */
const S = {
  header: {
    display: 'flex',
    justifyContent: 'space-between',
    alignItems: 'flex-start',
    marginBottom: 28,
    flexWrap: 'wrap' as const,
    gap: 12,
  },
  title: {
    fontSize: 22,
    fontWeight: 700,
    color: '#1e293b',
    margin: 0,
  },
  subtitle: {
    fontSize: 13,
    color: '#64748b',
    marginTop: 4,
  },
  headerActions: {
    display: 'flex',
    gap: 10,
  },
  cancelButton: {
    background: 'transparent',
    color: '#64748b',
    border: '1px solid #e2e8f0',
    borderRadius: 6,
    padding: '9px 18px',
    fontSize: 13,
    cursor: 'pointer',
    whiteSpace: 'nowrap' as const,
  },
  draftButton: {
    background: 'transparent',
    color: '#64748b',
    border: '1px solid #94a3b8',
    borderRadius: 8,
    padding: '11px 18px',
    fontSize: 14,
    fontWeight: 600,
    cursor: 'pointer',
    width: '100%',
  },
  saveButton: {
    background: '#3b82f6',
    color: '#ffffff',
    border: 'none',
    borderRadius: 6,
    padding: '9px 18px',
    fontSize: 13,
    fontWeight: 600,
    cursor: 'pointer',
  },
  error: {
    background: '#fef2f2',
    color: '#ef4444',
    border: '1px solid #fecaca',
    borderRadius: 6,
    padding: '10px 12px',
    fontSize: 13,
    marginBottom: 20,
  },
  leftCol: {},
  rightCol: {
    display: 'flex',
    flexDirection: 'column' as const,
    gap: 16,
  },
  sideCard: {
    background: '#ffffff',
    border: '1px solid #e2e8f0',
    borderRadius: 8,
    padding: 16,
  },
  sideNote: {
    fontSize: 11,
    color: '#94a3b8',
    marginBottom: 8,
    marginTop: 2,
  },
  field: {
    marginBottom: 20,
  },
  label: {
    display: 'block',
    fontSize: 13,
    fontWeight: 600,
    color: '#374151',
    marginBottom: 6,
  },
  required: {
    color: '#ef4444',
  },
  input: {
    width: '100%',
    padding: '9px 12px',
    border: '1px solid #e2e8f0',
    borderRadius: 6,
    fontSize: 14,
    color: '#1e293b',
    outline: 'none',
    boxSizing: 'border-box' as const,
  },
  textarea: {
    width: '100%',
    padding: '9px 12px',
    border: '1px solid #e2e8f0',
    borderRadius: 6,
    fontSize: 14,
    color: '#1e293b',
    outline: 'none',
    resize: 'vertical' as const,
    lineHeight: 1.6,
    boxSizing: 'border-box' as const,
  },
  toggleLabel: {
    display: 'flex',
    alignItems: 'center',
    fontSize: 13,
    color: '#374151',
    cursor: 'pointer',
  },
  overlay: {
    position: 'fixed' as const,
    inset: 0,
    background: 'rgba(0,0,0,0.4)',
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    zIndex: 100,
  },
  dialog: {
    background: '#ffffff',
    borderRadius: 8,
    padding: '24px 28px',
    width: 340,
    boxShadow: '0 4px 24px rgba(0,0,0,0.15)',
  },
  dialogText: {
    fontSize: 14,
    color: '#1e293b',
    marginBottom: 20,
    marginTop: 0,
    lineHeight: 1.6,
  },
  dialogActions: {
    display: 'flex',
    justifyContent: 'flex-end',
    gap: 10,
  },
};

export default ReportFormPage;
