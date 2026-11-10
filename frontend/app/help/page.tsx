import Link from "next/link";
import { Header } from "../../components/shared/header";
import { SiteFooter } from "../../components/shared/site-footer";
import { Icon } from "../../components/shared/icon";
export const metadata = { title: "Trung tâm trợ giúp | StayNest" };
const topics = [
  {
    id: "dat-phong",
    title: "Tìm và đặt phòng",
    icon: "search",
    intro: "Từ một điểm đến đến một đơn phòng rõ ràng.",
    faqs: [
      [
        "Làm thế nào để đặt phòng?",
        "Chọn điểm đến, ngày nhận/trả, số khách và số phòng. Mở chỗ nghỉ, kiểm tra loại phòng và điều kiện của gói, rồi tiếp tục nhập thông tin liên hệ để tạo đơn.",
      ],
      [
        "Giá hiển thị là mỗi đêm hay cả chuyến đi?",
        "Kết quả tìm kiếm hiển thị tổng giá cho kỳ lưu trú và số phòng đã chọn. Trang chi tiết gói có giá hiển thị mỗi phòng/đêm. Tổng tiền chính thức và giá từng đêm được chốt trong đơn.",
      ],
      [
        "Chọn gói đã giữ phòng chưa?",
        "Chưa. Phòng được kiểm tra và giữ khi tạo đơn thành công. Trước thời điểm đó, người khác có thể đặt phòng và tình trạng trống có thể thay đổi.",
      ],
    ],
  },
  {
    id: "thanh-toan",
    title: "Thanh toán và giữ chỗ",
    icon: "calendar",
    intro: "Biết rõ trạng thái trước khi thực hiện bước tiếp theo.",
    faqs: [
      [
        "Đơn chờ thanh toán giữ phòng bao lâu?",
        "Đơn PENDING giữ phòng trong 15 phút. Xem thời gian còn lại trong chi tiết đơn. Nếu đơn hết hạn, phòng không còn được giữ bởi đơn đó; bạn cần tìm lại phòng nếu vẫn muốn đặt.",
      ],
      [
        "Quay về từ cổng thanh toán đã có nghĩa là trả tiền thành công chưa?",
        "Chưa. Hãy mở chi tiết đơn và lịch sử thanh toán để xem trạng thái từ hệ thống. Nếu vừa thanh toán mà đơn chưa cập nhật, kiểm tra lại thay vì thanh toán thêm ngay.",
      ],
      [
        "Có thể thanh toán thật trong môi trường thử nghiệm không?",
        "Môi trường thử nghiệm hiện chưa hỗ trợ giao dịch thanh toán thật. Không dùng thẻ hoặc chuyển tiền thật để thử. Đơn giá 0đ có thể được xác nhận mà không cần thanh toán.",
      ],
    ],
  },
  {
    id: "huy-don",
    title: "Hủy đơn và hoàn tiền",
    icon: "check",
    intro: "Điều kiện của gói đã chọn luôn cần được kiểm tra trước khi hủy.",
    faqs: [
      [
        "Tôi hủy đơn ở đâu?",
        "Vào Đơn của tôi, mở chi tiết đơn và chọn Yêu cầu hủy đơn nếu trạng thái còn cho phép. Xem chính sách, nhập lý do và xác nhận. Bạn có thể chọn Giữ lại đơn để dừng thao tác.",
      ],
      [
        "Mọi gói đều được hủy miễn phí không?",
        "Không. Mốc miễn phí và mức phạt phụ thuộc gói đã đặt và thời điểm hủy. Chính sách trong đơn là chính sách đã được chốt lúc tạo, không phải cấu hình gói mới nhất.",
      ],
      [
        "Đơn đã hủy có nghĩa là đã hoàn tiền chưa?",
        "Không. Hủy đơn và hoàn tiền là hai trạng thái riêng. Theo dõi lịch sử thanh toán và hoàn tiền trong chi tiết đơn; không suy ra đã hoàn tiền chỉ từ trạng thái Đã hủy.",
      ],
    ],
  },
  {
    id: "tai-khoan",
    title: "Tài khoản và đơn của tôi",
    icon: "people",
    intro: "Đăng nhập đúng tài khoản đã dùng để đặt chỗ.",
    faqs: [
      [
        "Không thấy đơn vừa đặt thì làm sao?",
        "Kiểm tra bạn đã đăng nhập đúng email, chọn Tất cả trạng thái và làm mới danh sách. Nếu yêu cầu tạo đơn bị gián đoạn, kiểm tra danh sách đơn trước khi đặt lại.",
      ],
      [
        "Vì sao không mở được một đơn?",
        "Bạn cần đăng nhập tài khoản có quyền xem đơn. Việc biết mã đơn không cho phép xem đơn của người khác.",
      ],
      [
        "Tôi là chủ cơ sở thì vào đâu?",
        "Tài khoản đã được cấp quyền Partner có mục Quản lý cơ sở trong menu tài khoản. Tài khoản khách mới không tự có quyền quản lý cơ sở.",
      ],
    ],
  },
];
export default function HelpPage() {
  return (
    <>
      <Header />
      <main id="noi-dung-chinh" tabIndex={-1} className="help-page">
        <section className="info-hero">
          <div className="container">
            <nav className="breadcrumbs" aria-label="Đường dẫn">
              <Link href="/">Trang chủ</Link>
              <span>/</span>
              <span>Trợ giúp</span>
            </nav>
            <span className="eyebrow">ĐỒNG HÀNH CÙNG CHUYẾN ĐI</span>
            <h1>Bạn cần tìm câu trả lời nào?</h1>
            <p>
              Hướng dẫn ngắn để tìm phòng, theo dõi đơn và hiểu điều kiện đặt
              chỗ.
            </p>
            <Link className="blue-button" href="/bookings">
              Mở đơn của tôi <Icon name="arrow" size={16} />
            </Link>
          </div>
        </section>
        <div className="container help-layout">
          <nav className="help-topics" aria-label="Chủ đề trợ giúp">
            {topics.map((topic) => (
              <a key={topic.id} href={`#${topic.id}`}>
                <Icon name={topic.icon} size={18} />
                {topic.title}
              </a>
            ))}
          </nav>
          <div className="help-content">
            {topics.map((topic) => (
              <section
                id={topic.id}
                key={topic.id}
                className="help-topic"
                tabIndex={-1}
              >
                <span className="help-topic-icon">
                  <Icon name={topic.icon} size={24} />
                </span>
                <h2>{topic.title}</h2>
                <p>{topic.intro}</p>
                <div className="faq-list">
                  {topic.faqs.map(([question, answer]) => (
                    <details key={question}>
                      <summary>{question}</summary>
                      <p>{answer}</p>
                    </details>
                  ))}
                </div>
              </section>
            ))}
          </div>
        </div>
      </main>
      <SiteFooter />
    </>
  );
}
