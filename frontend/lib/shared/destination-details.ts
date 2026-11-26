export interface DestinationDetailMeta {
  quickInfo: string;
  keyPoints: string[];
  faqs: {
    question: string;
    answer: string;
  }[];
  travelGuides: {
    title: string;
    paragraphs: string[];
  }[];
}

export const destinationDetailsMap: Record<string, DestinationDetailMeta> = {
  "da-lat": {
    quickInfo:
      "Đà Lạt là thành phố du lịch nổi tiếng với khí hậu ôn đới mát mẻ quanh năm, được mệnh danh là thành phố ngàn hoa với nhiều cảnh quan thiên nhiên hùng vĩ và di sản văn hóa phong phú. Du khách có thể dễ dàng tìm kiếm và đặt các lựa chọn lưu trú đa dạng, từ resort cao cấp đến homestay ấm cúng thông qua StayNest để tối ưu chi phí và trải nghiệm.",
    keyPoints: [
      "Thời điểm lý tưởng nhất để ghé thăm là từ tháng 11 đến tháng 4, đặc biệt là tháng 12 khi diễn ra Lễ hội hoa Đà Lạt.",
      "Các địa điểm tham quan thiên nhiên nổi bật bao gồm Thác Datanla, Thung Lũng Vàng, Thác Prenn và Langbiang.",
      "Hệ thống kiến trúc độc đáo thu hút du khách như Crazy House, Chùa Linh Phước, Ga Đà Lạt và Dinh Bảo Đại.",
      "Ẩm thực đặc trưng phong phú với các món như bánh mì xíu mại, lẩu gà lá é và bánh tráng nướng.",
      "Các hoạt động giải trí hấp dẫn bao gồm Tour Săn Mây, Tắm Suối Nước Nóng và Đu dây mạo hiểm High Rope Course.",
      "Nền tảng StayNest cung cấp nhiều lựa chọn chỗ nghỉ uy tín, từ resort sang trọng đến homestay mộc mạc.",
      "Phương tiện di chuyển phổ biến đến thành phố là máy bay thông qua Sân bay Liên Khương hoặc xe khách từ các thành phố lớn.",
      "Khi đặt phòng qua StayNest, người dùng có thể tiếp cận các đánh giá thực tế và chính sách hủy phòng linh hoạt.",
    ],
    faqs: [
      {
        question: "Giá trung bình của một khách sạn ở Đà Lạt là bao nhiêu?",
        answer:
          "Giá trung bình cho một khách sạn 3 sao ở Đà Lạt dao động từ 450.000 ₫ đến 850.000 ₫ mỗi đêm. Khách sạn 4-5 sao hoặc resort ven hồ Tuyền Lâm có giá từ 1.500.000 ₫ đến 3.500.000 ₫ mỗi đêm tùy thời điểm đặt.",
      },
      {
        question: "Giá trung bình của một khách sạn ở Đà Lạt vào cuối tuần này là bao nhiêu?",
        answer:
          "Vào dịp cuối tuần (thứ Sáu - Chủ Nhật), giá phòng thường tăng khoảng 15-25% so với ngày thường. Bạn nên đặt trước ít nhất 1-2 tuần qua StayNest để có mức giá tốt nhất.",
      },
      {
        question: "Giá trung bình của một khách sạn ở Đà Lạt vào tối nay là bao nhiêu?",
        answer:
          "Nếu đặt phòng trong ngày hôm nay, bạn có thể tìm thấy các ưu đãi phút chót hấp dẫn trên StayNest với giá từ 320.000 ₫ cho homestay trung tâm.",
      },
      {
        question: "Đâu là những khách sạn tốt nhất ở Đà Lạt gần Crazy House?",
        answer:
          "Các chỗ nghỉ xuất sắc gần Biệt thự Hằng Nga (Crazy House) bao gồm Nhà Bên Dốc Homestay, Thông Xanh Retreat và các boutique hotel dọc đường Huỳnh Thúc Kháng.",
      },
      {
        question: "Đâu là những khách sạn tốt nhất ở Đà Lạt gần Chợ Đà Lạt?",
        answer:
          "Khu vực quanh Hồ Xuân Hương và Chợ Đà Lạt tập trung nhiều khách sạn thuận tiện đi bộ như các khách sạn trên đường Nguyễn Thị Minh Khai, Phan Bội Châu và Nam Kỳ Khởi Nghĩa.",
      },
    ],
    travelGuides: [
      {
        title: "Khám Phá Đà Lạt Qua Những Điều Thú Vị",
        paragraphs: [
          "Đà Lạt, thành phố của ngàn hoa, không chỉ nổi tiếng với khí hậu mát mẻ quanh năm mà còn chứa đựng nhiều điều thú vị mà ít ai biết đến. Nơi đây được mệnh danh là 'thành phố ngàn hoa' với hàng trăm loài hoa đua nở quanh năm, từ hoa hồng, cẩm tú cầu đến hoa dã quỳ. Mỗi loài hoa đều mang đến một màu sắc thái riêng, tạo nên bức tranh thiên nhiên tuyệt đẹp.",
          "Bên cạnh đó, Đà Lạt còn nổi bật với những phong tục tập quán độc đáo. Một trong những nét văn hóa ẩm thực ấn tượng là các món ăn đặc sản nơi đây như bánh mì xíu mại, sữa đậu nành nóng hổi hay bánh tráng nướng giòn rụm bên bếp than hồng.",
        ],
      },
      {
        title: "Những Lý Do Khiến Đà Lạt Trở Thành Điểm Đến Không Thể Bỏ Qua",
        paragraphs: [
          "Đà Lạt là một trong những điểm đến lý tưởng cho những ai yêu thích khám phá vẻ đẹp thiên nhiên và tìm kiếm sự bình yên. Với khí hậu ôn hòa quanh năm, bạn có thể tận hưởng không khí trong lành và cảnh sắc thiên nhiên hùng vĩ tại Thác Datanla, Thung Lũng Vàng hay ngắm bình minh trên đỉnh Langbiang.",
          "Không chỉ có thiên nhiên, Đà Lạt còn là nơi lưu giữ nhiều di sản kiến trúc độc đáo như Crazy House, Chùa Linh Phước và Ga Đà Lạt. Những địa điểm này là nơi lý tưởng để tìm hiểu về văn hóa và lịch sử của xứ sở sương mù.",
        ],
      },
      {
        title: "Điểm Đến Thân Thiện Với Gia Đình Tại Đà Lạt",
        paragraphs: [
          "Nếu bạn đi cùng gia đình, Đà Lạt có rất nhiều hoạt động thú vị cho mọi lứa tuổi. Công viên Hoa Đà Lạt là nơi các em nhỏ có thể thỏa thích ngắm nhìn muôn hoa khoe sắc và chụp ảnh kỷ niệm.",
          "Bên cạnh đó, Thác Prenn và Khu du lịch Hồ Tuyền Lâm mang đến các hoạt động dã ngoại ngoài trời mát mẻ, chèo thuyền kayak và đạp vịt thư giãn.",
        ],
      },
      {
        title: "Các Lễ Hội Và Sự Kiện Đặc Sắc Tại Đà Lạt",
        paragraphs: [
          "Đà Lạt tổ chức nhiều lễ hội hấp dẫn quanh năm, tiêu biểu nhất là Festival Hoa Đà Lạt diễn ra định kỳ vào cuối năm. Lễ hội thu hút hàng triệu du khách đến chiêm ngưỡng những đại cảnh hoa hoành tráng và các chương trình nghệ thuật đường phố sống động.",
        ],
      },
      {
        title: "Thông Tin Vận Chuyển Đến Đà Lạt",
        paragraphs: [
          "Có nhiều phương tiện để đến Đà Lạt từ các thành phố lớn như Hà Nội và TP. Hồ Chí Minh. Sân bay Liên Khương cách trung tâm khoảng 30 km với xe buýt sân bay và taxi phục vụ liên tục.",
          "Từ TP. Hồ Chí Minh, xe khách giường nằm cao cấp hoạt động 24/7 với thời gian di chuyển khoảng 6-8 giờ qua cung đường đèo Bảo Lộc thơ mộng.",
        ],
      },
    ],
  },
  "ha-noi": {
    quickInfo:
      "Thủ đô Hà Nội nghìn năm văn hiến là trung tâm văn hóa lịch sử của Việt Nam, nổi tiếng với 36 phố phường cổ kính, Hồ Gươm thanh bình và nền ẩm thực đường phố tinh tế. StayNest cung cấp hàng loạt khách sạn boutique, homestay phố cổ và khách sạn 5 sao sang trọng giúp bạn tận hưởng trọn vẹn nét đẹp thủ đô.",
    keyPoints: [
      "Mùa thu Hà Nội (tháng 9 đến tháng 11) là thời điểm đẹp nhất trong năm với thời tiết se lạnh và hương hoa sữa nồng nàn.",
      "Các di tích lịch sử nổi tiếng: Văn Miếu Quốc Tử Giám, Hoàng thành Thăng Long, Lăng Chủ tịch Hồ Chí Minh.",
      "Khám phá Phố Cổ Hà Nội bằng xích lô hoặc tản bộ qua các phố Hàng Bạc, Hàng Mã, Hàng Đào.",
      "Thiên đường ẩm thực: Phở gia truyền, Bún chả Hàng Quạt, Chả cá Lã Vọng và Cà phê trứng Giảng.",
      "Đặt phòng qua StayNest đảm bảo xác thực chỗ nghỉ và hỗ trợ trực tuyến 24/7.",
    ],
    faqs: [
      {
        question: "Giá trung bình của một khách sạn ở Hà Nội là bao nhiêu?",
        answer: "Khách sạn 3 sao tại trung tâm Hà Nội có giá từ 550.000 ₫ đến 1.100.000 ₫ mỗi đêm.",
      },
      {
        question: "Nên ở khu vực nào khi du lịch Hà Nội?",
        answer: "Quận Hoàn Kiếm và Phố Cổ là lựa chọn hàng đầu cho khách du lịch lần đầu vì thuận tiện đi bộ đến Hồ Gươm, chợ đêm và các quán ăn nổi tiếng.",
      },
    ],
    travelGuides: [
      {
        title: "Khám Phá Hà Nội Qua Những Con Phố Rêu Phong",
        paragraphs: [
          "Hà Nội mang vẻ đẹp trầm mặc cổ kính xen lẫn nhịp sống hiện đại. Đi dạo quanh Hồ Gươm sáng sớm hay thưởng thức tách cà phê trứng thơm béo là trải nghiệm khó quên của mỗi du khách.",
        ],
      },
    ],
  },
};

export function getDestinationDetails(slug: string, cityName: string): DestinationDetailMeta {
  if (destinationDetailsMap[slug]) {
    return destinationDetailsMap[slug];
  }
  // Default dynamic template for other cities
  return {
    quickInfo: `${cityName} là điểm đến du lịch tuyệt vời tại Việt Nam với nhiều thắng cảnh thiên nhiên, ẩm thực độc đáo và nét văn hóa hiếu khách. StayNest đồng hành cùng bạn tìm kiếm khách sạn, resort và homestay lý tưởng nhất.`,
    keyPoints: [
      `Thời điểm lý tưởng nhất để ghé thăm ${cityName} là vào mùa khô với thời tiết mát mẻ và trong lành.`,
      `Các điểm tham quan nổi bật và trung tâm vui chơi giải trí đa dạng phù hợp cho cả gia đình và nhóm bạn.`,
      `Ẩm thực địa phương phong phú với các món đặc sản trứ danh mang đậm hương vị bản địa.`,
      `Đặt phòng qua StayNest giúp bạn tiếp cận giá ưu đãi và nhiều chính sách miễn phí hủy linh hoạt.`,
    ],
    faqs: [
      {
        question: `Giá trung bình của một khách sạn ở ${cityName} là bao nhiêu?`,
        answer: `Tại ${cityName}, giá phòng dao động từ 400.000 ₫ cho homestay/khách sạn bình dân đến trên 1.500.000 ₫ cho các khu nghỉ dưỡng cao cấp.`,
      },
      {
        question: `Làm sao để đặt phòng giá tốt tại ${cityName}?`,
        answer: `Bạn có thể tìm kiếm trên StayNest trước ngày đi từ 1-2 tuần và sử dụng các bộ lọc sắp xếp 'Giá thấp nhất trước' để chọn phòng phù hợp nhất.`,
      },
    ],
    travelGuides: [
      {
        title: `Kinh Nghiệm Du Lịch ${cityName}`,
        paragraphs: [
          `${cityName} luôn chào đón du khách với vẻ đẹp riêng biệt theo từng mùa. Hãy chuẩn bị hành trang và đặt phòng sớm qua StayNest để có kỳ nghỉ trọn vẹn nhất.`,
        ],
      },
    ],
  };
}
