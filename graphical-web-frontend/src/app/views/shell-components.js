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

export function copyButton(text, copyId, label) {
  const button = createViewElement('button', {
    className: 'clone-copy', text: label,
    attributes: { type: 'button', 'data-copy': copyId },
  });
  const status = createViewElement('span', {
    className: 'copy-status', attributes: { role: 'status', 'aria-live': 'polite' },
  });
  button.addEventListener('click', async () => {
    try {
      await navigator.clipboard.writeText(text);
      status.textContent = 'Copied';
    } catch {
      status.textContent = 'Copy unavailable. Select and copy the text.';
    }
  });
  return [button, status];
}

export const ERROR_REFERENCE_GUIDANCE = 'If the error continues, search the server log for the reference below.';

export function createErrorReference(reference, marker) {
  const help = createViewElement('div', {
    className: 'review-failure-reference', attributes: { [marker]: '' },
  });
  return appendViewChildren(help,
    createViewElement('p', { text: 'Error reference' }),
    createViewElement('code', { text: reference }),
    ...copyButton(reference, 'review-failure-reference', 'Copy reference'));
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

function createHeadingArtwork() {
  const artwork = createViewElement('span', {
    className: 'page-heading-artwork',
    attributes: { 'aria-hidden': 'true' },
  });
  appendViewChildren(
    artwork,
    createViewElement('span', { className: 'page-orbit page-orbit--outer' }),
    createViewElement('span', { className: 'page-orbit page-orbit--inner' }),
    createViewElement('span', { className: 'page-star page-star--one' }),
    createViewElement('span', { className: 'page-star page-star--two' }),
    createViewElement('span', { className: 'page-star page-star--three' }),
  );
  return artwork;
}

export function createPageHeader({ eyebrow, title, description }) {
  const header = createViewElement('div', { className: 'page-heading' });
  const copy = createViewElement('div', { className: 'page-heading-copy' });
  if (eyebrow) {
    const eyebrowElement = createViewElement('p', { className: 'page-eyebrow' });
    appendViewChildren(
      eyebrowElement,
      createViewElement('span', {
        className: 'page-eyebrow-signal',
        attributes: { 'aria-hidden': 'true' },
      }),
    );
    eyebrowElement.append(String(eyebrow));
    appendViewChildren(copy, eyebrowElement);
  }
  appendViewChildren(copy, createViewElement('h1', { text: title }));
  if (description) {
    appendViewChildren(copy, createViewElement('p', {
      className: 'page-description',
      text: description,
    }));
  }
  appendViewChildren(header, copy, createHeadingArtwork());
  return header;
}

export function createSectionHeading({ id, title, description }) {
  const header = createViewElement('div', { className: 'section-heading' });
  const titleRow = createViewElement('div', { className: 'section-title-row' });
  appendViewChildren(
    titleRow,
    createViewElement('span', {
      className: 'section-heading-signal',
      attributes: { 'aria-hidden': 'true' },
    }),
    createViewElement('h2', {
      text: title,
      attributes: id ? { id } : undefined,
    }),
  );
  appendViewChildren(header, titleRow);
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
    title: 'Planned capabilities',
    description: 'Roadmap only; these destinations are not active in the current shell.',
  }));

  const list = createViewElement('ul', { className: 'capability-list' });
  for (const capability of PLANNED_CAPABILITIES) {
    const item = createViewElement('li', {
      className: 'capability-item',
      attributes: { 'aria-disabled': 'true' },
    });
    const copy = createViewElement('span', { className: 'capability-copy' });
    copy.append(`${capability} `);
    appendViewChildren(copy, createViewElement('span', {
      className: 'planned-token',
      text: 'Planned',
    }));
    appendViewChildren(
      item,
      createViewElement('span', { className: 'capability-dot', attributes: { 'aria-hidden': 'true' } }),
      copy,
    );
    appendViewChildren(list, item);
  }
  appendViewChildren(section, list);
  return section;
}

// createEntityForm — a create form backed ONLY by an advertised create-*
// affordance href from router state. It never constructs a route where a
// link is absent: the affordance is attached as data-create-affordance and
// submission delegates the admitted value to the supplied router action.
export function createEntityForm({
  affordance,
  headingLabel,
  fieldLabel,
  fieldName,
  placeholder,
  initialValue,
  submitLabel = 'Create',
  onSubmit,
  submissionFeedback,
}) {
  const form = createViewElement('form', {
    className: 'create-form',
    attributes: {
      'data-create-affordance': affordance,
      'aria-label': headingLabel,
    },
  });

  const field = createViewElement('label', {
    className: 'create-field',
    text: fieldLabel,
  });
  const input = createViewElement('input', {
    className: 'create-input',
    attributes: {
      type: 'text',
      name: fieldName,
      placeholder,
      ...(initialValue ? { value: initialValue } : {}),
      required: true,
      'aria-label': fieldLabel,
    },
  });
  appendViewChildren(field, input);

  const submit = createViewElement('button', {
    className: 'button button--primary',
    text: submitLabel,
    attributes: { type: 'submit' },
  });
  const status = submissionFeedback && createViewElement('span', {
    className: 'create-form-status', text: submissionFeedback.initial, attributes: { role: 'status' },
  });
  appendViewChildren(form, field, status, submit);

  form.addEventListener('submit', async (event) => {
    if (typeof event?.preventDefault === 'function') {
      event.preventDefault();
    }
    const value = typeof input?.value === 'string' ? input.value.trim() : '';
    if (value.length === 0 || typeof onSubmit !== 'function') {
      return;
    }
    if (!status) {
      onSubmit(value);
      input.value = '';
      return;
    }
    if (submit.getAttribute('aria-disabled') === 'true') return;
    input.readOnly = true;
    submit.setAttribute('aria-disabled', 'true');
    status.textContent = submissionFeedback.pending;
    try {
      await onSubmit(value);
      input.value = '';
      status.textContent = '';
    } catch (error) {
      status.textContent = submissionFeedback.failure(error);
    } finally {
      input.readOnly = false;
      submit.setAttribute('aria-disabled', 'false');
    }
  });
  return form;
}

export function createEntityMarker(kind) {
  const normalizedKind = kind === 'repository' ? 'repository' : 'group';
  const marker = createViewElement('span', {
    className: `entity-marker entity-marker--${normalizedKind}`,
    attributes: { 'aria-hidden': 'true' },
  });
  appendViewChildren(marker, createViewElement('span', {
    className: 'entity-marker-glyph',
  }));
  return marker;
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
