import { useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Download,
  Play,
  Settings,
  Square,
  Trash2,
} from 'lucide-react';
import { ExportSheet } from './components/ExportSheet';
import { OfflineIndicator } from './components/OfflineIndicator';
import { PWAInstallButton } from './components/PWAInstallButton';
import { SettingsDialog } from './components/SettingsDialog';
import { useWalkTracker } from './hooks/useWalkTracker';
import {
  calculateCompressionPercent,
  formatDistance,
  formatDuration,
  formatSpeed,
  formatWalkDate,
} from './utils/geo';

export default function App() {
  const {
    active,
    settings,
    updateSettings,
    storage,
    mostRecentWalk,
    selectedWalk,
    selectedWalkId,
    setSelectedWalkId,
    lastCompletedWalk,
    overwroteNotice,
    dismissOverwroteNotice,
    useSimulatedGps,
    setUseSimulatedGps,
    startWalk,
    stopWalk,
    removeWalk,
  } = useWalkTracker();

  const [settingsOpen, setSettingsOpen] = useState(false);
  const [exportOpen, setExportOpen] = useState(false);

  const { unit, maxSavedWalks } = settings;

  // All stored walk metrics are metric (meters & m/s); convert at display time based on settings.unit
  const isLive = active.isRecording;
  const displayedWalk = isLive ? null : selectedWalk;

  const distanceMeters = isLive
    ? active.distanceMeters
    : displayedWalk?.distanceMeters ?? 0;
  const durationMs = isLive
    ? active.elapsedMs
    : displayedWalk?.durationMs ?? 0;
  const averageSpeedMps = isLive
    ? active.averageSpeedMps
    : displayedWalk?.averageSpeedMps ?? 0;
  const pointCount = isLive
    ? active.coordinates.length
    : displayedWalk?.coordinates.length ?? 0;
  const rawPointCount = isLive
    ? active.rawPointCount
    : displayedWalk?.rawPointCount ?? 0;

  const distFmt = formatDistance(distanceMeters, unit);
  const speedFmt = formatSpeed(averageSpeedMps, unit);
  const compressionPct = calculateCompressionPercent(rawPointCount, pointCount);

  // Export is disabled while recording (after Start) and becomes active after Stop when a saved walk is selected
  const canExport =
    !active.isRecording &&
    displayedWalk !== null &&
    displayedWalk.coordinates.length > 0;

  const liveSubtitle =
    active.gpsStatus === 'acquiring'
      ? 'Acquiring GPS signal…'
      : active.gpsStatus === 'simulated'
        ? 'Recording test GPS every 2s'
        : active.currentAccuracy !== null
          ? `Recording every 2s · ±${Math.round(active.currentAccuracy)}m accuracy`
          : 'Recording GPS every 2s';

  const justSavedDisplayedWalk =
    !isLive &&
    lastCompletedWalk !== null &&
    displayedWalk?.id === lastCompletedWalk.id;

  return (
    <div className="min-h-dvh bg-[#F7F7F5] text-[#11181C] flex flex-col">
      <OfflineIndicator />

      {/* Compact Top Bar */}
      <header className="bg-white border-b border-[#DDE1DC]">
        <div className="max-w-2xl mx-auto px-4 sm:px-6 h-12 flex items-center justify-between gap-4">
          <span className="font-display text-lg font-bold tracking-tight text-[#11181C] whitespace-nowrap shrink-0">
            Follow Me
          </span>

          <div className="flex items-center gap-2 shrink-0">
            <PWAInstallButton />
            <button
              type="button"
              onClick={() => setSettingsOpen(true)}
              className="min-h-[38px] px-3 py-1.5 rounded-xl bg-[#F7F7F5] hover:bg-[#ECEEEB] border border-[#DDE1DC] text-[#11181C] text-xs sm:text-sm font-medium flex items-center gap-1.5 transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              <Settings className="w-4 h-4 text-[#55605B] shrink-0" />
              <span>Settings</span>
            </button>
          </div>
        </div>
      </header>

      {/* Compact Single-Screen Layout: Main Card -> Dataset Picker -> Action Buttons */}
      <main className="max-w-2xl w-full mx-auto px-4 sm:px-6 pt-3 pb-4 flex flex-col gap-3">
        {/* GPS Error Alert */}
        {active.gpsError && (
          <div
            role="alert"
            className="bg-[#FDF2F2] border border-[#F3C6C2] text-[#8F2317] rounded-2xl px-3.5 py-2.5 text-xs sm:text-sm flex items-start gap-2.5"
          >
            <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
            <p className="font-medium">{active.gpsError}</p>
          </div>
        )}

        {/* Rolling Storage Overwrite Notification */}
        {overwroteNotice && (
          <div className="bg-white border border-[#DDE1DC] rounded-2xl px-3.5 py-2 text-xs text-[#37423C] flex items-center justify-between gap-3">
            <span>{overwroteNotice}</span>
            <button
              type="button"
              onClick={dismissOverwroteNotice}
              className="text-xs font-medium text-[#146C43] hover:underline whitespace-nowrap shrink-0 cursor-pointer"
            >
              Dismiss
            </button>
          </div>
        )}

        {/* Unified Main Walk Card */}
        <section className="bg-white border border-[#DDE1DC] rounded-2xl p-4 sm:p-5 space-y-3">
          <div className="flex items-start justify-between gap-3">
            <div className="min-w-0">
              <div className="flex items-center gap-2 flex-wrap">
                <h1 className="font-display text-lg sm:text-xl font-semibold text-[#11181C]">
                  {isLive
                    ? 'Current Walk'
                    : displayedWalk
                      ? `Walk #${displayedWalk.walkNumber}`
                      : 'New Walk'}
                </h1>
                {!isLive &&
                  displayedWalk &&
                  displayedWalk.id === mostRecentWalk?.id && (
                    <span className="text-xs font-medium text-[#146C43]">
                      · Latest
                    </span>
                  )}
                {!isLive && displayedWalk?.isSimulated && (
                  <span className="text-xs text-[#55605B]">· Test GPS</span>
                )}
              </div>
              <p className="text-xs text-[#55605B] mt-0.5 truncate">
                {isLive
                  ? liveSubtitle
                  : displayedWalk
                    ? formatWalkDate(displayedWalk.startedAt)
                    : 'Press Start below to begin recording your walk'}
              </p>
            </div>

            {!isLive && displayedWalk && (
              <button
                type="button"
                onClick={() => removeWalk(displayedWalk.id)}
                aria-label={`Delete Walk #${displayedWalk.walkNumber}`}
                title="Delete walk dataset"
                className="min-h-[40px] min-w-[40px] -mr-1.5 -mt-1.5 flex items-center justify-center rounded-xl text-[#747F7A] hover:text-[#C93B2B] hover:bg-[#FDF2F2] transition-colors shrink-0 cursor-pointer"
              >
                <Trash2 className="w-4 h-4" />
              </button>
            )}
          </div>

          {/* Compact inline completion notice right after pressing Stop */}
          {justSavedDisplayedWalk && (
            <div
              aria-live="polite"
              className="bg-[#EFF7F2] border border-[#BFE0CD] rounded-xl px-3 py-1.5 text-xs text-[#0F472B] flex items-center justify-between gap-2"
            >
              <span className="flex items-center gap-1.5 font-medium">
                <CheckCircle2 className="w-3.5 h-3.5 text-[#146C43] shrink-0" />
                <span>Walk #{displayedWalk.walkNumber} saved</span>
              </span>
              <span className="text-[#3C6650] tabular-nums shrink-0">
                {storage.walks.length}/{maxSavedWalks} stored
              </span>
            </div>
          )}

          {/* Primary Walk Metrics: Distance Walked, Time Walked, Average Speed */}
          <div className="space-y-2.5">
            <div className="bg-[#F7F7F5] rounded-xl px-4 py-3 flex items-baseline justify-between gap-4">
              <div>
                <p className="text-xs font-medium text-[#55605B]">
                  Distance walked
                </p>
                <p className="mt-0.5 font-mono text-3xl sm:text-4xl font-semibold text-[#11181C] tabular-nums leading-tight">
                  {distFmt.value}
                </p>
              </div>
              <span className="text-sm sm:text-base font-medium text-[#55605B]">
                {distFmt.label}
              </span>
            </div>

            <div className="grid grid-cols-2 gap-2.5">
              <div className="bg-[#F7F7F5] rounded-xl px-3.5 py-3">
                <p className="text-xs font-medium text-[#55605B]">Time walked</p>
                <p className="mt-1 font-mono text-xl sm:text-2xl font-semibold text-[#11181C] tabular-nums leading-tight">
                  {formatDuration(durationMs)}
                </p>
              </div>

              <div className="bg-[#F7F7F5] rounded-xl px-3.5 py-3">
                <p className="text-xs font-medium text-[#55605B]">
                  Average speed
                </p>
                <p className="mt-1 font-mono text-xl sm:text-2xl font-semibold text-[#11181C] tabular-nums leading-tight">
                  {speedFmt.value}
                  <span className="text-xs sm:text-sm font-sans font-medium text-[#55605B] ml-1">
                    {speedFmt.label}
                  </span>
                </p>
              </div>
            </div>
          </div>

          {/* Quiet Compression Metadata (no raw coordinates displayed) */}
          <div className="pt-2.5 border-t border-[#ECEEEB] text-xs text-[#55605B] flex flex-wrap items-center gap-x-2 gap-y-1 tabular-nums">
            <span>
              {pointCount} {pointCount === 1 ? 'point' : 'points'} stored
            </span>
            <span aria-hidden="true">·</span>
            <span>
              {rawPointCount} GPS {rawPointCount === 1 ? 'sample' : 'samples'}
            </span>
            {compressionPct > 0 && (
              <>
                <span aria-hidden="true">·</span>
                <span className="text-[#146C43] font-medium">
                  {compressionPct}% compressed
                </span>
              </>
            )}
          </div>
        </section>

        {/* Dataset Picker (Below the Main Card, Latest -> Oldest) */}
        {storage.walks.length > 0 && (
          <div>
            <label htmlFor="walk-dataset-select" className="sr-only">
              Select walk dataset
            </label>
            <select
              id="walk-dataset-select"
              value={selectedWalkId ?? ''}
              disabled={isLive}
              onChange={(e) => setSelectedWalkId(e.target.value)}
              className="w-full min-h-[44px] px-3.5 py-2 rounded-xl border border-[#DDE1DC] bg-white text-sm font-medium text-[#11181C] disabled:opacity-55 disabled:cursor-not-allowed focus:outline-none focus:border-[#146C43] focus:ring-2 focus:ring-[#146C43]/20 cursor-pointer"
            >
              {storage.walks.map((walk, idx) => {
                const d = formatDistance(walk.distanceMeters, unit);
                return (
                  <option key={walk.id} value={walk.id}>
                    {idx === 0 ? 'Latest · ' : ''}
                    Walk #{walk.walkNumber} — {formatWalkDate(walk.startedAt)} ({d.value} {d.label})
                  </option>
                );
              })}
            </select>
          </div>
        )}

        {/* Primary Action Buttons directly beneath card & picker (no empty space, no scrolling) */}
        <div className="grid grid-cols-3 gap-2.5 pt-0.5">
          <button
            type="button"
            onClick={startWalk}
            disabled={active.isRecording}
            className="min-h-[50px] px-3 rounded-xl bg-[#146C43] hover:bg-[#0F5634] active:scale-[0.98] disabled:bg-[#D5E3DA] disabled:text-[#5C7A6B] text-white font-semibold text-sm sm:text-base flex items-center justify-center gap-1.5 transition-all cursor-pointer disabled:cursor-not-allowed whitespace-nowrap"
          >
            <Play className="w-4 h-4 fill-current shrink-0" />
            <span>Start</span>
          </button>

          <button
            type="button"
            onClick={stopWalk}
            disabled={!active.isRecording}
            className="min-h-[50px] px-3 rounded-xl bg-[#C93B2B] hover:bg-[#A92E20] active:scale-[0.98] disabled:bg-[#E7D8D6] disabled:text-[#967470] text-white font-semibold text-sm sm:text-base flex items-center justify-center gap-1.5 transition-all cursor-pointer disabled:cursor-not-allowed whitespace-nowrap"
          >
            <Square className="w-4 h-4 fill-current shrink-0" />
            <span>Stop</span>
          </button>

          <button
            type="button"
            onClick={() => setExportOpen(true)}
            disabled={!canExport}
            className="min-h-[50px] px-3 rounded-xl bg-[#11181C] hover:bg-[#232F36] active:scale-[0.98] disabled:bg-[#D5DAD4] disabled:text-[#747F7A] text-white font-semibold text-sm sm:text-base flex items-center justify-center gap-1.5 transition-all cursor-pointer disabled:cursor-not-allowed whitespace-nowrap"
          >
            <Download className="w-4 h-4 shrink-0" />
            <span>Export</span>
          </button>
        </div>
      </main>

      {/* Settings Dialog */}
      <SettingsDialog
        open={settingsOpen}
        onClose={() => setSettingsOpen(false)}
        settings={settings}
        onUpdateSettings={updateSettings}
        savedWalkCount={storage.walks.length}
        useSimulatedGps={useSimulatedGps}
        onToggleSimulatedGps={setUseSimulatedGps}
        isRecording={active.isRecording}
      />

      {/* Export Sheet for the currently displayed saved walk */}
      <ExportSheet
        open={exportOpen}
        onClose={() => setExportOpen(false)}
        walk={displayedWalk}
      />
    </div>
  );
}
