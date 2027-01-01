import { useState } from "react";

export default function useSidebarCollapse(layoutCollapsed, onLayoutCollapseChange) {
  const [localCollapsed, setLocalCollapsed] = useState(false);
  const [hovered, setHovered] = useState(false);
  const [focusWithin, setFocusWithin] = useState(false);
  const collapsed = layoutCollapsed ?? localCollapsed;

  const setCollapsed = (next) => {
    const value = typeof next === "function" ? next(collapsed) : next;
    setLocalCollapsed(value);
    onLayoutCollapseChange?.(value);
    setHovered(false);
    setFocusWithin(false);
  };

  return {
    collapsed,
    expanded: !collapsed || hovered || focusWithin,
    toggle: () => setCollapsed((value) => !value),
    onMouseEnter: () => { if (collapsed) setHovered(true); },
    onMouseLeave: () => setHovered(false),
    onFocus: () => { if (collapsed) setFocusWithin(true); },
    onBlur: (event) => {
      if (!event.currentTarget.contains(event.relatedTarget)) setFocusWithin(false);
    },
  };
}
