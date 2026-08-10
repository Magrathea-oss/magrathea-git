const ATTRIBUTE_PROPERTIES = {
  'aria-busy': 'ariaBusy',
  'aria-current': 'ariaCurrent',
  'aria-describedby': 'ariaDescribedBy',
  'aria-disabled': 'ariaDisabled',
  'aria-hidden': 'ariaHidden',
  'aria-label': 'ariaLabel',
  'aria-labelledby': 'ariaLabelledBy',
  'aria-live': 'ariaLive',
  class: 'className',
  for: 'htmlFor',
};

export const PLANNED_CAPABILITIES = Object.freeze([
  'Issues',
  'Merge requests',
  'CI/CD',
  'Activity',
  'Stars',
  'Notifications',
  'Administration',
  'Settings',
]);

export function setViewAttribute(node, name, value) {
  if (value == null || node == null) {
    return;
  }
  if (typeof node.setAttribute === 'function') {
    node.setAttribute(name, String(value));
    return;
  }
  node[ATTRIBUTE_PROPERTIES[name] ?? name] = String(value);
}

export function createViewElement(tagName, { className, text, attributes } = {}) {
  const node = document.createElement(tagName);
  if (className) {
    node.className = className;
  }
  if (text != null) {
    node.textContent = String(text);
  }
  for (const [name, value] of Object.entries(attributes ?? {})) {
    setViewAttribute(node, name, value);
  }
  return node;
}

export function appendViewChildren(parent, ...children) {
  for (const child of children.flat()) {
    if (child != null) {
      parent.append(child);
    }
  }
  return parent;
}

export function clearView(node) {
  if (typeof node.replaceChildren === 'function') {
    node.replaceChildren();
    return;
  }
  node.innerHTML = '';
  if (Array.isArray(node.children)) {
    node.children.length = 0;
  }
}

export function createPageHeader({ eyebrow, title, description }) {
  const header = createViewElement('div', { className: 'page-heading' });
  if (eyebrow) {
    appendViewChildren(header, createViewElement('p', {
      className: 'page-eyebrow',
      text: eyebrow,
    }));
  }
  appendViewChildren(header, createViewElement('h1', { text: title }));
  if (description) {
    appendViewChildren(header, createViewElement('p', {
      className: 'page-description',
      text: description,
    }));
  }
  return header;
}

export function createSectionHeading({ id, title, description }) {
  const header = createViewElement('div', { className: 'section-heading' });
  appendViewChildren(header, createViewElement('h2', {
    text: title,
    attributes: id ? { id } : undefined,
  }));
  if (description) {
    appendViewChildren(header, createViewElement('p', { text: description }));
  }
  return header;
}

export function createStatusPanel({
  tone = 'neutral',
  title,
  message,
  role = 'status',
  live = 'polite',
  actionLabel,
  onAction,
}) {
  const panel = createViewElement('div', {
    className: `status-panel status-panel--${tone}`,
    attributes: { role, 'aria-live': live },
  });
  const marker = createViewElement('span', {
    className: 'status-marker',
    attributes: { 'aria-hidden': 'true' },
  });
  const copy = createViewElement('div', { className: 'status-copy' });
  appendViewChildren(
    copy,
    createViewElement('strong', { text: title }),
    createViewElement('p', { text: message }),
  );
  appendViewChildren(panel, marker, copy);

  if (actionLabel && typeof onAction === 'function') {
    const action = createViewElement('button', {
      className: 'button button--primary',
      text: actionLabel,
      attributes: { type: 'button' },
    });
    action.addEventListener('click', onAction);
    appendViewChildren(panel, action);
  }
  return panel;
}

export function createLoadingStatus(context) {
  const status = createViewElement('div', {
    className: 'loading-status',
    attributes: {
      role: 'status',
      'aria-live': 'polite',
      'aria-label': `Updating ${context}`,
    },
  });
  const indicator = createViewElement('span', {
    className: 'loading-indicator',
    attributes: { 'aria-hidden': 'true' },
  });
  appendViewChildren(
    status,
    indicator,
    createViewElement('span', { text: `Updating ${context}…` }),
  );
  return status;
}

export function createPlannedCapabilities() {
  const section = createViewElement('section', {
    className: 'capability-section',
    attributes: { 'aria-labelledby': 'planned-capabilities-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'planned-capabilities-title',
    title: 'Forge horizon',
    description: 'These capabilities are visible for orientation but are not available in this shell.',
  }));

  const list = createViewElement('ul', { className: 'capability-list' });
  for (const capability of PLANNED_CAPABILITIES) {
    const item = createViewElement('li', { className: 'capability-item' });
    const copy = createViewElement('span', { className: 'capability-copy' });
    copy.append(`${capability} `);
    appendViewChildren(copy, createViewElement('span', {
      className: 'planned-token',
      text: 'Planned',
    }));
    appendViewChildren(item, copy);
    appendViewChildren(list, item);
  }
  appendViewChildren(section, list);
  return section;
}

export function createEntityMarker(label) {
  return createViewElement('span', {
    className: 'entity-marker',
    text: label,
    attributes: { 'aria-hidden': 'true' },
  });
}

export function advertisedHref(resource) {
  const link = resource?._links?.self;
  const href = Array.isArray(link) ? link[0]?.href : link?.href;
  return typeof href === 'string' && href.trim() ? href : null;
}

export function isUnmodifiedPrimaryActivation(event) {
  return event == null || (
    (event.button == null || event.button === 0)
    && !event.metaKey
    && !event.ctrlKey
    && !event.shiftKey
    && !event.altKey
  );
}
