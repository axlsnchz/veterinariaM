// Mostrar u ocultar contraseña
document.querySelectorAll('[data-mostrar]').forEach(function (boton) {
  boton.addEventListener('click', function () {
    var input = document.getElementById(boton.dataset.mostrar);
    var ver = input.type === 'password';
    input.type = ver ? 'text' : 'password';
    boton.textContent = ver ? 'Ocultar' : 'Mostrar';
    boton.setAttribute('aria-pressed', ver);
  });
});

// Contador de caracteres en los campos de motivo
document.querySelectorAll('textarea[maxlength]').forEach(function (campo) {
  var contador = document.getElementById(campo.id + '-contador');
  if (!contador) return;
  var actualizar = function () { contador.textContent = campo.value.length + ' de ' + campo.maxLength + ' caracteres'; };
  campo.addEventListener('input', actualizar);
  actualizar();
});

// Confirmación personalizada con <dialog> para todos los form[data-confirmar]
(function () {
  var forms = document.querySelectorAll('form[data-confirmar]');
  if (!forms.length) return;
  var dlg = document.createElement('dialog');
  dlg.className = 'modal-confirmar';
  dlg.setAttribute('aria-labelledby', 'modal-conf-titulo');
  dlg.innerHTML =
    '<h2 id="modal-conf-titulo">Confirmar acción</h2>' +
    '<p class="modal-conf-msg"></p>' +
    '<div class="acciones">' +
      '<button type="button" class="btn" data-conf-cancelar>Cancelar</button>' +
      '<button type="button" class="btn btn-primario" data-conf-ok>Confirmar</button>' +
    '</div>';
  document.body.appendChild(dlg);
  var msgEl = dlg.querySelector('.modal-conf-msg');
  var btnCancelar = dlg.querySelector('[data-conf-cancelar]');
  var btnOk = dlg.querySelector('[data-conf-ok]');
  var pendiente = null;

  btnCancelar.addEventListener('click', function () { dlg.close(); });
  dlg.addEventListener('close', function () {
    if (pendiente && pendiente.origen) pendiente.origen.focus();
    pendiente = null;
  });
  btnOk.addEventListener('click', function () {
    if (!pendiente) return;
    var f = pendiente.form;
    var sub = pendiente.submitter;
    pendiente = null;
    dlg.close();
    f.dataset.confirmado = '1';
    if (sub && f.requestSubmit) f.requestSubmit(sub);
    else f.submit();
  });

  forms.forEach(function (form) {
    form.addEventListener('submit', function (e) {
      if (form.dataset.confirmado === '1') {
        delete form.dataset.confirmado;
        return;
      }
      e.preventDefault();
      var sub = e.submitter || form.querySelector('button[type="submit"]');
      var texto = form.dataset.confirmar || '¿Deseas continuar?';
      var destructiva = (sub && (sub.classList.contains('btn-peligro') || sub.classList.contains('btn-texto-peligro')))
        || /baja|cancelar|deshabilitar|eliminar/i.test(texto);
      msgEl.textContent = texto;
      btnOk.className = destructiva ? 'btn btn-peligro' : 'btn btn-primario';
      pendiente = { form: form, submitter: sub, origen: document.activeElement };
      dlg.showModal();
      btnCancelar.focus();
    });
  });
})();

// Validación en vivo en formularios POST con campos restringidos
(function () {
  function mensajeError(el) {
    if (el.validity.valid) return '';
    if (el.validity.valueMissing) return 'Este campo es obligatorio.';
    if (el.validity.rangeUnderflow) return 'El valor mínimo es ' + el.min + '.';
    if (el.validity.rangeOverflow) return 'El valor máximo es ' + el.max + '.';
    if (el.validity.stepMismatch) return 'Captura un valor válido (paso ' + el.step + ').';
    if (el.validity.tooShort) return 'Escribe al menos ' + el.minLength + ' caracteres.';
    if (el.validity.typeMismatch) return 'El formato no es válido.';
    if (el.validity.patternMismatch) return el.dataset.mensaje || 'El formato no es válido.';
    return el.validationMessage || 'Revisa este campo.';
  }

  document.querySelectorAll('form[method="post"]').forEach(function (form) {
    var campos = Array.from(form.querySelectorAll('input, select, textarea')).filter(function (el) {
      return el.type !== 'hidden' && !el.disabled
        && (el.required || el.min !== '' || el.max !== '' || el.pattern || el.minLength > 0);
    });
    if (!campos.length) return;
    var botones = Array.from(form.querySelectorAll('button[type="submit"]')).filter(function (b) {
      return !b.hasAttribute('formmethod');
    });

    function actualizarBoton() {
      var valido = form.checkValidity();
      botones.forEach(function (b) { b.disabled = !valido; });
    }

    function mostrar(el, forzar) {
      var cont = el.closest('.campo');
      if (!cont) return;
      var err = cont.querySelector('.error-vivo');
      if (!err) {
        err = document.createElement('p');
        err.className = 'error-campo error-vivo';
        cont.appendChild(err);
      }
      var msg = (forzar || el.dataset.tocado === '1') ? mensajeError(el) : '';
      err.textContent = msg;
      err.hidden = !msg;
      if (msg) el.setAttribute('aria-invalid', 'true');
      else if (el.dataset.tocado === '1') el.removeAttribute('aria-invalid');
    }

    campos.forEach(function (el) {
      el.addEventListener('blur', function () {
        el.dataset.tocado = '1';
        mostrar(el, true);
        actualizarBoton();
      });
      el.addEventListener('input', function () {
        if (el.dataset.tocado === '1') mostrar(el, true);
        actualizarBoton();
      });
      el.addEventListener('change', function () {
        el.dataset.tocado = '1';
        mostrar(el, true);
        actualizarBoton();
      });
    });
    actualizarBoton();
  });
})();

// Scroll suave y foco accesible cuando hay errores del servidor
(function () {
  var invalido = document.querySelector('[aria-invalid="true"]');
  var alerta = document.querySelector('.aviso-error');
  var objetivo = invalido || alerta;
  if (!objetivo) return;
  if (objetivo === alerta && !objetivo.hasAttribute('tabindex')) objetivo.setAttribute('tabindex', '-1');
  objetivo.scrollIntoView({ behavior: 'smooth', block: 'center' });
  try { objetivo.focus({ preventScroll: true }); } catch (_) {}
})();

// Evita doble envío y muestra que se está guardando
document.querySelectorAll('form[method="post"]').forEach(function (form) {
  form.addEventListener('submit', function (e) {
    var boton = e.submitter;
    if (e.defaultPrevented || !boton || boton.hasAttribute('formmethod')) return;
    setTimeout(function () { boton.disabled = true; boton.textContent = 'Guardando…'; }, 0);
  });
});
