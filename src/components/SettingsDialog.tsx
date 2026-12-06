import { useEffect, useState } from 'react';
import { Minus, Plus, X } from 'lucide-react';
import type { AppSettings, DistanceUnit } from '../types/walk';
import {
  MAX_ALLOWED_WALKS,
  MIN_SAVED_WALKS,
  clampMaxSavedWalks,
} from '../utils/geo';

interface SettingsDialogProps {
  open: boolean;
  onClose: () => void;
  settings: AppSettings;
  onUpdateSettings: (patch: Partial<AppSettings>) => void;
  savedWalkCount: number;
  useSimulatedGps: boolean;
  onToggleSimulatedGps: (enabled: boolean) => void;
  isRecording: boolean;
}

const PRESET_LIMITS = [7, 14, 30, 99] as const;

export function SettingsDialog({
  open,
  onClose,
  settings,
  onUpdateSettings,
  savedWalkCount,
  useSimulatedGps,
  onToggleSimulatedGps,
  isRecording,
}: SettingsDialogProps) {
  const [limitInput, setLimitInput] = useState<string>(
    String(settings.maxSavedWalks)
  );

  useEffect(() => {
    if (open) {
      setLimitInput(String(settings.maxSavedWalks));
    }
  }, [open, settings.maxSavedWalks]);

  if (!open) return null;

  const parsedLimit = Number.parseInt(limitInput, 10);
  const effectiveLimit = Number.isNaN(parsedLimit)
    ? settings.maxSavedWalks
    : clampMaxSavedWalks(parsedLimit);

  const willTrimCount = Math.max(0, savedWalkCount - effectiveLimit);

  const handleSelectUnit = (nextUnit: DistanceUnit) => {
    onUpdateSettings({ unit: nextUnit });
  };

  const applyLimitIfSafe = (nextLimit: number) => {
    setLimitInput(String(nextLimit));
    if (nextLimit >= savedWalkCount) {
      onUpdateSettings({ maxSavedWalks: nextLimit });
    }
  };

  const adjustLimit = (delta: number) => {
    const next = clampMaxSavedWalks(effectiveLimit + delta);
    applyLimitIfSafe(next);
  };

  const handleLimitChange = (raw: string) => {
    if (raw === '') {
      setLimitInput('');
      return;
    }
    const digitsOnly = raw.replace(/\D/g, '').slice(0, 2);
    if (digitsOnly === '') {
      setLimitInput('');
      return;
    }
    const num = Number.parseInt(digitsOnly, 10);
    const clamped = Math.min(MAX_ALLOWED_WALKS, num);
    setLimitInput(String(clamped));
    if (clamped >= MIN_SAVED_WALKS && clamped >= savedWalkCount) {
      onUpdateSettings({ maxSavedWalks: clamped });
    }
  };

  const handleLimitBlur = () => {
    setLimitInput(String(effectiveLimit));
    if (effectiveLimit >= savedWalkCount) {
      onUpdateSettings({ maxSavedWalks: effectiveLimit });
    }
  };

  const handleDone = () => {
    if (effectiveLimit !== settings.maxSavedWalks) {
      onUpdateSettings({ maxSavedWalks: effectiveLimit });
    }
    onClose();
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-black/45 backdrop-blur-xs p-0 sm:p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="settings-dialog-title"
      onClick={handleDone}
    >
      <div
        className="w-full sm:max-w-md bg-white rounded-t-3xl sm:rounded-2xl border border-[#DDE1DC] shadow-xl max-h-[88dvh] flex flex-col overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Mobile grab handle */}
        <div className="sm:hidden pt-3 pb-1 flex justify-center">
          <div className="w-10 h-1.5 rounded-full bg-[#D0D5CE]" />
        </div>

        <div className="flex items-start justify-between gap-4 px-5 pt-3 pb-3 border-b border-[#ECEEEB]">
          <div>
            <h2
              id="settings-dialog-title"
              className="font-display text-lg font-semibold text-[#11181C]"
            >
              Settings
            </h2>
            <p className="text-xs text-[#55605B] mt-0.5">
              Stored in metric; displayed in your chosen units
            </p>
          </div>
          <button
            type="button"
            onClick={handleDone}
            aria-label="Close settings"
            className="min-h-[44px] min-w-[44px] -mr-2 -mt-2 flex items-center justify-center rounded-xl text-[#55605B] hover:text-[#11181C] hover:bg-[#F1F3F0] transition-colors cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="p-5 space-y-5 overflow-y-auto">
          {/* Distance & Speed Units — applies immediately */}
          <div className="space-y-2">
            <label className="block text-sm font-semibold text-[#11181C]">
              Display Units
            </label>
            <div
              className="grid grid-cols-2 gap-1.5 p-1 bg-[#ECEEEB] rounded-xl"
              role="radiogroup"
              aria-label="Display units"
            >
              <button
                type="button"
                role="radio"
                aria-checked={settings.unit === 'mi'}
                onClick={() => handleSelectUnit('mi')}
                className={`min-h-[44px] px-3 py-2 text-sm font-medium rounded-lg transition-colors whitespace-nowrap cursor-pointer ${
                  settings.unit === 'mi'
                    ? 'bg-white text-[#11181C] shadow-xs'
                    : 'text-[#55605B] hover:text-[#11181C]'
                }`}
              >
                Miles (mi / mph)
              </button>
              <button
                type="button"
                role="radio"
                aria-checked={settings.unit === 'km'}
                onClick={() => handleSelectUnit('km')}
                className={`min-h-[44px] px-3 py-2 text-sm font-medium rounded-lg transition-colors whitespace-nowrap cursor-pointer ${
                  settings.unit === 'km'
                    ? 'bg-white text-[#11181C] shadow-xs'
                    : 'text-[#55605B] hover:text-[#11181C]'
                }`}
              >
                Kilometers (km / km/h)
              </button>
            </div>
          </div>

          {/* Rolling Walk Datasets Limit (1..99) */}
          <div className="space-y-2.5">
            <div>
              <label
                htmlFor="rolling-walks-input"
                className="block text-sm font-semibold text-[#11181C]"
              >
                Rolling Walk Datasets to Persist
              </label>
              <p className="text-xs text-[#55605B] mt-0.5">
                Keep {MIN_SAVED_WALKS}–{MAX_ALLOWED_WALKS} walks; new walks
                overwrite the oldest once full.
              </p>
            </div>

            <div className="flex items-center gap-2.5">
              <button
                type="button"
                onClick={() => adjustLimit(-1)}
                disabled={effectiveLimit <= MIN_SAVED_WALKS}
                aria-label="Decrease rolling walk count"
                className="min-h-[44px] min-w-[44px] rounded-xl bg-[#F7F7F5] hover:bg-[#ECEEEB] disabled:opacity-40 border border-[#DDE1DC] text-[#11181C] flex items-center justify-center transition-colors cursor-pointer disabled:cursor-not-allowed"
              >
                <Minus className="w-4 h-4" />
              </button>

              <input
                id="rolling-walks-input"
                type="text"
                inputMode="numeric"
                value={limitInput}
                onChange={(e) => handleLimitChange(e.target.value)}
                onBlur={handleLimitBlur}
                aria-describedby="rolling-walks-range"
                className="w-24 min-h-[44px] px-3 rounded-xl border border-[#C8CFC7] bg-white text-center font-mono text-base font-semibold text-[#11181C] tabular-nums focus:outline-none focus:border-[#146C43] focus:ring-2 focus:ring-[#146C43]/20"
              />

              <button
                type="button"
                onClick={() => adjustLimit(1)}
                disabled={effectiveLimit >= MAX_ALLOWED_WALKS}
                aria-label="Increase rolling walk count"
                className="min-h-[44px] min-w-[44px] rounded-xl bg-[#F7F7F5] hover:bg-[#ECEEEB] disabled:opacity-40 border border-[#DDE1DC] text-[#11181C] flex items-center justify-center transition-colors cursor-pointer disabled:cursor-not-allowed"
              >
                <Plus className="w-4 h-4" />
              </button>

              <span
                id="rolling-walks-range"
                className="text-xs text-[#55605B] tabular-nums"
              >
                max {MAX_ALLOWED_WALKS}
              </span>
            </div>

            <div className="flex items-center gap-2 flex-wrap">
              {PRESET_LIMITS.map((preset) => (
                <button
                  key={preset}
                  type="button"
                  onClick={() => applyLimitIfSafe(preset)}
                  className={`min-h-[36px] px-3 py-1 rounded-lg text-xs font-medium font-mono tabular-nums border transition-colors cursor-pointer whitespace-nowrap ${
                    effectiveLimit === preset
                      ? 'bg-[#EFF7F2] border-[#146C43] text-[#0F5634]'
                      : 'bg-white border-[#DDE1DC] text-[#55605B] hover:text-[#11181C] hover:bg-[#F7F7F5]'
                  }`}
                >
                  {preset} walks
                </button>
              ))}
            </div>

            {willTrimCount > 0 && (
              <p className="text-xs text-[#9A3412] bg-[#FFF7ED] border border-[#FED7AA] rounded-xl px-3 py-2">
                Applying this limit will remove the {willTrimCount} oldest saved{' '}
                {willTrimCount === 1 ? 'walk' : 'walks'} to keep the{' '}
                {effectiveLimit} most recent.
              </p>
            )}
          </div>

          {/* Optional Indoor GPS Test Mode */}
          <div className="pt-3.5 border-t border-[#ECEEEB] flex items-center justify-between gap-4">
            <div>
              <p className="text-sm font-semibold text-[#11181C]">
                Test GPS Mode
              </p>
              <p className="text-xs text-[#55605B] mt-0.5">
                Simulate a 2-second GPS walk for indoor testing
              </p>
            </div>
            <label className="inline-flex items-center min-h-[44px] cursor-pointer">
              <input
                type="checkbox"
                checked={useSimulatedGps}
                disabled={isRecording}
                onChange={(e) => onToggleSimulatedGps(e.target.checked)}
                className="w-5 h-5 rounded border-[#C8CFC7] accent-[#146C43] cursor-pointer disabled:opacity-50"
              />
            </label>
          </div>
        </div>

        {/* Footer Action */}
        <div className="px-5 py-3.5 border-t border-[#ECEEEB] bg-[#FAFBF9] flex items-center justify-end">
          <button
            type="button"
            onClick={handleDone}
            className="w-full sm:w-auto min-h-[44px] px-6 py-2 rounded-xl bg-[#146C43] hover:bg-[#0F5634] text-white text-sm font-semibold transition-colors cursor-pointer whitespace-nowrap"
          >
            Done
          </button>
        </div>
      </div>
    </div>
  );
}
