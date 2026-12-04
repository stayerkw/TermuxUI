# HamedOS Design System 0.1

## Visual direction
Minimal, premium, technical. Dark graphite surfaces with restrained teal accent. Avoid visual clutter and oversized decorative gradients.

## Colors
- Background: `#0B1014`
- Surface: `#121B21`
- Surface elevated: `#1A272F`
- Primary: `#25C7B7`
- Primary pressed: `#159B91`
- Text: `#F2F6F7`
- Secondary text: `#9BAEB4`
- Border: `#263840`
- Warning: `#F2B85B`
- Error: `#F16D72`
- Success: `#55C995`

## Typography
- Arabic: Noto Sans Arabic (bundle only if license and APK size are acceptable; otherwise use Android system fallback).
- Latin: Roboto / system sans.
- Headings: medium/semibold.
- Numeric status values: tabular figures where available.

## Layout
- 8dp spacing grid.
- Minimum touch target: 48dp.
- Cards radius: 18dp.
- Buttons radius: 14dp.
- Screen horizontal padding: 20dp.
- Support portrait first; landscape later.

## Components
- Status card.
- Primary start/stop action.
- Secondary action tiles.
- Bottom navigation (Home, Apps, Files, Settings).
- Inline runtime log/error panel.

## Interaction rules
- Never show "Running" unless the runtime confirms it.
- During starter prototype, label the runtime state "Demo" / "تجريبي".
- Confirm destructive actions.
- Do not hide errors behind generic success messages.
