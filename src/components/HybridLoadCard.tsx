import React, { useState, useMemo } from 'react';
import { Activity, Zap, AlertTriangle, CheckCircle2, TrendingDown } from 'lucide-react';
import type { DailyHybridLoad } from '../utils/hybridLoad';

interface HybridLoadCardProps {
  data: DailyHybridLoad[];
  currentAcwr?: number;
}

type AcwrStatus = {
  label: string;
  badgeClass: string;
  accentColor: string;
  icon: React.ReactNode;
  advice: string;
};

function getAcwrStatus(acwr: number): AcwrStatus {
  if (acwr > 1.3) {
    return {
      label: 'SOBRECARGA',
      badgeClass: 'bg-rose-500/10 text-rose-400 border-rose-500/30',
      accentColor: 'text-rose-400',
      icon: <AlertTriangle className="w-3.5 h-3.5 text-rose-400" />,
      advice: 'Fatiga neuromuscular acumulada. Prioriza Zona 2 o descarga de accesorios.',
    };
  }
  if (acwr < 0.8) {
    return {
      label: 'DESCARGA / BAJO',
      badgeClass: 'bg-amber-500/10 text-amber-400 border-amber-500/30',
      accentColor: 'text-amber-400',
      icon: <TrendingDown className="w-3.5 h-3.5 text-amber-400" />,
      advice: 'Estímulo agudo por debajo de tu base crónica. Margen para sesión intensa.',
    };
  }
  return {
    label: 'ZONA ÓPTIMA',
    badgeClass: 'bg-emerald-500/10 text-emerald-400 border-emerald-500/30',
    accentColor: 'text-emerald-400',
    icon: <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" />,
    advice: 'Equilibrio ideal entre tensión mecánica y recuperación autonómica.',
  };
}

function formatShortDay(dateStr: string): { weekday: string; dayNum: string } {
  const date = new Date(`${dateStr}T12:00:00`);
  const weekday = new Intl.DateTimeFormat('es-ES', { weekday: 'short' })
    .format(date)
    .replace('.', '')
    .toUpperCase();
  const dayNum = new Intl.DateTimeFormat('es-ES', { day: '2-digit' }).format(date);
  return { weekday, dayNum };
}

export const HybridLoadCard: React.FC<HybridLoadCardProps> = ({ data, currentAcwr = 1.08 }) => {
  const recentDays = useMemo(() => data.slice(-7), [data]);
  const [selectedIndex, setSelectedIndex] = useState<number>(Math.max(0, recentDays.length - 1));

  const selectedDay = recentDays[selectedIndex] ?? {
    date: '2026-11-26',
    rawNeuromuscularScore: 0,
    equivalentCardioLoad: 0,
    fitbitCardioLoad: 0,
    hybridTotalLoad: 0,
    effectiveSets: 0,
  };

  const activeAcwr = selectedDay.hybridAcwr ?? currentAcwr;
  const status = getAcwrStatus(activeAcwr);

  const maxLoad = useMemo(() => {
    const peak = Math.max(...recentDays.map((d) => d.hybridTotalLoad), 20);
    return Math.ceil(peak / 5) * 5;
  }, [recentDays]);

  const weeklyTotals = useMemo(() => {
    return recentDays.reduce(
      (acc, d) => ({
        hybrid: acc.hybrid + d.hybridTotalLoad,
        nml: acc.nml + d.equivalentCardioLoad * 0.85,
        cardio: acc.cardio + d.fitbitCardioLoad,
      }),
      { hybrid: 0, nml: 0, cardio: 0 },
    );
  }, [recentDays]);

  return (
    <section className="w-full rounded-2xl bg-zinc-950 border border-zinc-800/90 p-5 text-zinc-100 shadow-2xl">
      <div className="flex items-start justify-between gap-4 pb-4 border-b border-zinc-800/80">
        <div>
          <span className="text-[11px] font-mono uppercase tracking-[0.18em] text-zinc-500">
            Telemetría Híbrida · GymLog × Health
          </span>
          <h2 className="mt-1 text-lg font-semibold tracking-tight text-zinc-50">
            Carga Neuromuscular & ACWR
          </h2>
        </div>

        <div
          className={`flex items-center gap-1.5 px-2.5 py-1 rounded-full border text-[11px] font-mono font-medium tracking-wider ${status.badgeClass}`}
        >
          {status.icon}
          <span>{status.label}</span>
        </div>
      </div>

      <div className="grid grid-cols-3 gap-3 py-4 border-b border-zinc-800/80">
        <div>
          <p className="text-[11px] font-mono uppercase tracking-wider text-zinc-500">
            ACWR Híbrido
          </p>
          <div className="mt-1 flex items-baseline gap-1.5">
            <span className={`text-2xl font-bold font-mono tabular-nums ${status.accentColor}`}>
              {activeAcwr.toFixed(2)}
            </span>
            <span className="text-[11px] font-mono text-zinc-500">/ 1.30</span>
          </div>
        </div>

        <div>
          <p className="text-[11px] font-mono uppercase tracking-wider text-zinc-500">Carga Día</p>
          <div className="mt-1 flex items-baseline gap-1">
            <span className="text-2xl font-bold font-mono tabular-nums text-zinc-50">
              {selectedDay.hybridTotalLoad.toFixed(1)}
            </span>
            <span className="text-xs font-mono text-zinc-500">uds</span>
          </div>
        </div>

        <div>
          <p className="text-[11px] font-mono uppercase tracking-wider text-zinc-500">
            Acumulado 7d
          </p>
          <div className="mt-1 flex items-baseline gap-1">
            <span className="text-2xl font-bold font-mono tabular-nums text-zinc-200">
              {weeklyTotals.hybrid.toFixed(0)}
            </span>
            <span className="text-xs font-mono text-zinc-500">uds</span>
          </div>
        </div>
      </div>

      <div className="pt-5 pb-3">
        <div className="flex items-center justify-between mb-3">
          <span className="text-xs font-mono text-zinc-400">
            Distribución diaria (toca una barra para inspeccionar)
          </span>
          <div className="flex items-center gap-3 text-[11px] font-mono text-zinc-400">
            <span className="flex items-center gap-1.5">
              <span className="w-2 h-2 rounded-xs bg-amber-400" />
              Fuerza (NML)
            </span>
            <span className="flex items-center gap-1.5">
              <span className="w-2 h-2 rounded-xs bg-sky-400" />
              Cardio
            </span>
          </div>
        </div>

        <div className="relative h-40 flex items-end justify-between gap-2 pt-4 px-1">
          <div
            className="absolute inset-x-0 border-t border-dashed border-zinc-800 pointer-events-none flex justify-end"
            style={{ bottom: `${Math.min((20 / maxLoad) * 100, 95)}%` }}
          >
            <span className="text-[10px] font-mono text-zinc-600 -mt-4 pr-1">20 uds (Pico)</span>
          </div>

          {recentDays.map((day, idx) => {
            const isSelected = idx === selectedIndex;
            const nmlAdjusted = day.equivalentCardioLoad * 0.85;
            const cardioHeightPct = (day.fitbitCardioLoad / maxLoad) * 100;
            const nmlHeightPct = (nmlAdjusted / maxLoad) * 100;
            const { weekday, dayNum } = formatShortDay(day.date);

            return (
              <button
                key={day.date}
                type="button"
                onClick={() => setSelectedIndex(idx)}
                className={`group flex-1 flex flex-col items-center h-full justify-end focus:outline-none transition-opacity ${
                  isSelected ? 'opacity-100' : 'opacity-65 hover:opacity-90'
                }`}
              >
                <span
                  className={`mb-1.5 text-[11px] font-mono tabular-nums transition-colors ${
                    isSelected ? 'text-zinc-100 font-semibold' : 'text-zinc-500'
                  }`}
                >
                  {day.hybridTotalLoad.toFixed(1)}
                </span>

                <div
                  className={`w-full max-w-[34px] rounded-t-md overflow-hidden flex flex-col-reverse bg-zinc-900/90 transition-all ${
                    isSelected ? 'ring-1 ring-zinc-400/70' : ''
                  }`}
                  style={{ height: '104px' }}
                >
                  <div
                    style={{ height: `${cardioHeightPct}%` }}
                    className="w-full bg-sky-400/90 transition-all duration-300"
                  />
                  <div
                    style={{ height: `${nmlHeightPct}%` }}
                    className="w-full bg-amber-400 transition-all duration-300"
                  />
                </div>

                <div className="mt-2 text-center">
                  <div
                    className={`text-[10px] font-mono tracking-wider ${
                      isSelected ? 'text-zinc-100 font-bold' : 'text-zinc-500'
                    }`}
                  >
                    {weekday}
                  </div>
                  <div className="text-[10px] font-mono text-zinc-600">{dayNum}</div>
                </div>
              </button>
            );
          })}
        </div>
      </div>

      <div className="mt-2 rounded-xl bg-zinc-900/70 border border-zinc-800/80 p-3.5">
        <div className="flex items-center justify-between text-xs font-mono text-zinc-400 pb-2.5 border-b border-zinc-800/70">
          <span>DESGLOSE · {selectedDay.date}</span>
          <span>{selectedDay.effectiveSets} series efectivas</span>
        </div>

        <div className="grid grid-cols-2 gap-3 pt-2.5">
          <div className="flex items-center gap-2.5">
            <div className="p-2 rounded-lg bg-amber-400/10 text-amber-400">
              <Zap className="w-4 h-4" />
            </div>
            <div>
              <p className="text-[11px] font-mono text-zinc-500">NML GymLog (×0.85)</p>
              <p className="text-sm font-mono font-semibold tabular-nums text-zinc-100">
                +{(selectedDay.equivalentCardioLoad * 0.85).toFixed(2)} uds
                <span className="ml-1.5 text-[11px] font-normal text-zinc-500">
                  (Raw {selectedDay.rawNeuromuscularScore.toFixed(0)})
                </span>
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2.5">
            <div className="p-2 rounded-lg bg-sky-400/10 text-sky-400">
              <Activity className="w-4 h-4" />
            </div>
            <div>
              <p className="text-[11px] font-mono text-zinc-500">Cardio Load Fitbit</p>
              <p className="text-sm font-mono font-semibold tabular-nums text-zinc-100">
                +{selectedDay.fitbitCardioLoad.toFixed(2)} uds
              </p>
            </div>
          </div>
        </div>

        <p className="mt-3 pt-2.5 border-t border-zinc-800/70 text-xs text-zinc-400 leading-relaxed">
          {status.advice}
        </p>
      </div>
    </section>
  );
};
