<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<style>
    #chat-toggle-btn {
        position: fixed;
        bottom: 20px;
        right: 20px;
        width: 60px;
        height: 60px;
        border-radius: 50%;
        border: none;
        background: #198754;
        color: white;
        font-size: 24px;
        cursor: pointer;
        z-index: 9999;
        box-shadow: 0 4px 12px rgba(0,0,0,0.2);
    }

    #chatbox-container {
        position: fixed;
        bottom: 90px;
        right: 20px;
        width: 360px;
        height: 500px;
        background: white;
        border-radius: 12px;
        box-shadow: 0 6px 20px rgba(0,0,0,0.2);
        display: none;
        flex-direction: column;
        overflow: hidden;
        z-index: 9999;
        border: 1px solid #ddd;
    }

    #chatbox-header {
        background: #198754;
        color: white;
        padding: 12px;
        font-weight: bold;
    }

    #chatbox-messages {
    flex: 1;
    padding: 10px;
    overflow-y: auto;
    background: #ffffff;
    min-height: 0;
}

    .chat-message {
    margin-bottom: 10px;
    padding: 10px 14px;
    border-radius: 14px;
    max-width: 80%;
    width: fit-content;
    display: inline-block;
    word-wrap: break-word;
    white-space: normal;
}

    .user-message {
    background: #198754;
    color: white;
    margin-left: auto;
    text-align: left;
    display: block;
    width: fit-content;
}

    .bot-message {
    background: #e9ecef;
    color: black;
    margin-right: auto;
    display: block;
    width: fit-content;
}

    #chatbox-input-area {
        display: flex;
        border-top: 1px solid #ddd;
    }

    #chat-input {
        flex: 1;
        border: none;
        padding: 12px;
        outline: none;
    }

    #chat-send-btn {
        border: none;
        background: #198754;
        color: white;
        padding: 0 18px;
        cursor: pointer;
    }

    .chat-product {
        background: white;
        border: 1px solid #ddd;
        border-radius: 8px;
        padding: 8px;
        margin-top: 8px;
    }

    .chat-product img {
        width: 100%;
        max-height: 140px;
        object-fit: cover;
        border-radius: 6px;
        margin-bottom: 8px;
    }

    .chat-product-name {
        font-weight: bold;
        margin-bottom: 4px;
    }

    .chat-product-price {
        color: #dc3545;
        font-weight: bold;
        margin-bottom: 4px;
    }
</style>

<button id="chat-toggle-btn">🤖</button>

<div id="chatbox-container">
    <div id="chatbox-header">Trợ lý ảo thông minh</div>
    <div id="chatbox-messages"></div>
    <div id="chatbox-input-area">
        <input type="text" id="chat-input" placeholder="Type your question...">
        <button id="chat-send-btn">Gửi</button>
    </div>
</div>

<script>
    const chatToggleBtn = document.getElementById("chat-toggle-btn");
    const chatboxContainer = document.getElementById("chatbox-container");
    const chatboxMessages = document.getElementById("chatbox-messages");
    const chatInput = document.getElementById("chat-input");
    const chatSendBtn = document.getElementById("chat-send-btn");
appendMessage("Xin chào! Hãy hỏi tôi về sản phẩm, giá, màu, size hoặc tình trạng còn hàng.", "bot-message");
    chatToggleBtn.addEventListener("click", function () {
        chatboxContainer.style.display =
                chatboxContainer.style.display === "flex" ? "none" : "flex";
    });

    chatSendBtn.addEventListener("click", sendMessage);
    chatInput.addEventListener("keypress", function (e) {
        if (e.key === "Enter") {
            sendMessage();
        }
    });

    function appendMessage(text, className) {
        const div = document.createElement("div");
        div.className = "chat-message " + className;
        div.textContent = text;
        chatboxMessages.appendChild(div);
        chatboxMessages.scrollTop = chatboxMessages.scrollHeight;
    }

    function appendProducts(products) {
        products.forEach(function(product) {
            const div = document.createElement("div");
            div.className = "chat-product";

            let html = "";

            if (product.imageUrl) {
                html += '<img src="' + product.imageUrl + '" alt="' + product.productName + '">';
            }

            html += '<div class="chat-product-name">' + (product.productName || "") + '</div>';
            html += '<div>' + (product.categoryName || "") + '</div>';
            html += '<div class="chat-product-price">' + formatPrice(product.minPrice) + '</div>';
            html += '<div>' + (product.description || "") + '</div>';

            div.innerHTML = html;
            chatboxMessages.appendChild(div);
        });

        chatboxMessages.scrollTop = chatboxMessages.scrollHeight;
    }

    function formatPrice(price) {
        if (price === null || price === undefined) {
            return "Không rõ giá";
        }
        return Number(price).toLocaleString("vi-VN") + " VNĐ";
    }

    function sendMessage() {
        const message = chatInput.value.trim();
        if (!message) return;

        appendMessage(message, "user-message");
        chatInput.value = "";

        fetch("<%= request.getContextPath() %>/chat-endpoint", {
            method: "POST",
            headers: {
                "Content-Type": "application/json; charset=UTF-8"
            },
            body: JSON.stringify({message: message})
        })
        .then(function(res) { return res.json(); })
        .then(function(data) {
            appendMessage(data.message, "bot-message");
            if (data.products && data.products.length > 0) {
                appendProducts(data.products);
            }
        })
        .catch(function() {
            appendMessage("Không thể kết nối chatbot", "bot-message");
        });
    }
</script>