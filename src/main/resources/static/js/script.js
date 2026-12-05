// Rentaly - small progressive enhancements.

document.addEventListener('DOMContentLoaded', function () {

    // Auto-close flash messages after 5 seconds.
    document.querySelectorAll('.alert-dismissible').forEach(function (alert) {
        setTimeout(function () {
            if (window.bootstrap && bootstrap.Alert) {
                bootstrap.Alert.getOrCreateInstance(alert).close();
            }
        }, 5000);
    });

    // Live booking price preview on the car details page.
    var form = document.getElementById('bookingForm');
    if (!form) {
        return;
    }

    var price = parseFloat(form.getAttribute('data-price')) || 0;
    var pickup = document.getElementById('pickupDate');
    var returnDate = document.getElementById('returnDate');
    var daysEl = document.getElementById('summaryDays');
    var totalEl = document.getElementById('summaryTotal');

    var today = new Date().toISOString().split('T')[0];
    if (pickup) {
        pickup.min = today;
    }

    function updateSummary() {
        if (pickup && returnDate && pickup.value) {
            returnDate.min = pickup.value;
        }

        if (!pickup || !returnDate || !pickup.value || !returnDate.value) {
            if (daysEl) daysEl.textContent = '-';
            if (totalEl) totalEl.textContent = '-';
            return;
        }

        var start = new Date(pickup.value);
        var end = new Date(returnDate.value);
        var days = Math.round((end - start) / (1000 * 60 * 60 * 24));

        if (days > 0) {
            if (daysEl) daysEl.textContent = days;
            if (totalEl) totalEl.textContent = (days * price).toFixed(2);
        } else {
            if (daysEl) daysEl.textContent = '0';
            if (totalEl) totalEl.textContent = '0.00';
        }
    }

    if (pickup) pickup.addEventListener('change', updateSummary);
    if (returnDate) returnDate.addEventListener('change', updateSummary);
    updateSummary();
});
