// Script de inicialização do portfólio
document.addEventListener("DOMContentLoaded", () => {
    console.log("Portfólio de Lucas Jesus carregado com sucesso!");
});

document.addEventListener("DOMContentLoaded", () => {
    const uploadInput = document.getElementById("upload-photo");
    const profilePreview = document.getElementById("profile-preview");

    if (uploadInput && profilePreview) {
        uploadInput.addEventListener("change", (event) => {
            const file = event.target.files[0];
            if (file) {
                const reader = new FileReader();
                reader.onload = (e) => {
                    profilePreview.src = e.target.result;
                };
                reader.readAsDataURL(file);
            }
        });
    }
});