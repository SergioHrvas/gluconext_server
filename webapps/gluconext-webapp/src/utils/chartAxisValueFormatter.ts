import type { AxisValueFormatterContext } from '@mui/x-charts';

export function formatChartAxisTimestamp(
    value: number,
    context: AxisValueFormatterContext,
): string {
    const date = new Date(value);
    if (context.location === 'tick') {
        return date.toLocaleTimeString('es-ES', {
            hour: '2-digit',
            minute: '2-digit',
        });
    }
    return date.toLocaleString('es-ES', {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
    });
}
