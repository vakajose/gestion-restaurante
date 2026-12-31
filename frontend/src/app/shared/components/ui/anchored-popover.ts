export interface PopoverAnchorOptions {
  width: number;
  estimatedHeight: number;
  align: 'start' | 'end';
}

export interface PopoverPosition {
  top: number;
  left: number;
  maxHeight: number;
}

const GAP = 6;
const VIEWPORT_PADDING = 8;
const MIN_HEIGHT = 140;

/**
 * Posición `fixed` de un popover respecto de su disparador: abre hacia abajo, se voltea
 * hacia arriba si no cabe y nunca se sale del viewport (BUG-1103 / BUG-1106).
 */
export function anchorPopover(trigger: DOMRect, options: PopoverAnchorOptions): PopoverPosition {
  const { width, estimatedHeight, align } = options;
  const spaceBelow = window.innerHeight - trigger.bottom - VIEWPORT_PADDING;
  const spaceAbove = trigger.top - VIEWPORT_PADDING;
  const openUpward = spaceBelow < estimatedHeight && spaceAbove > spaceBelow;

  const available = (openUpward ? spaceAbove : spaceBelow) - GAP;
  const maxHeight = Math.max(MIN_HEIGHT, Math.min(estimatedHeight, available));
  const top = openUpward
    ? Math.max(VIEWPORT_PADDING, trigger.top - maxHeight - GAP)
    : trigger.bottom + GAP;

  const desiredLeft = align === 'end' ? trigger.right - width : trigger.left;
  const maxLeft = Math.max(VIEWPORT_PADDING, window.innerWidth - width - VIEWPORT_PADDING);
  const left = Math.min(maxLeft, Math.max(VIEWPORT_PADDING, desiredLeft));

  return { top, left, maxHeight };
}
