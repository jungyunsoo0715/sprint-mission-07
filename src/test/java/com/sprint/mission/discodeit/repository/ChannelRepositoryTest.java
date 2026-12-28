package com.sprint.mission.discodeit.repository;

import com.sprint.mission.discodeit.entity.Channel;
import com.sprint.mission.discodeit.entity.ChannelType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@EnableJpaAuditing
class ChannelRepositoryTest {
    @Autowired
    private ChannelRepository channelRepository;

    @Test
    void findAllByTypeOrIdInReturnsPublicAndSelectedPrivateChannels() {
        // given
        Channel notice = new Channel(ChannelType.PUBLIC, "공지", null);
        Channel joined = new Channel(ChannelType.PRIVATE, null, null);
        Channel other = new Channel(ChannelType.PRIVATE, null, null);
        channelRepository.saveAllAndFlush(List.of(notice, joined, other));

        // when
        List<Channel> channels = channelRepository.findAllByTypeOrIdIn(
            ChannelType.PUBLIC, List.of(joined.getId()));

        // then
        assertThat(channels).extracting(Channel::getId)
            .containsExactlyInAnyOrder(notice.getId(), joined.getId());
    }

    @Test
    void findAllByTypeOrIdInReturnsOnlyPublicChannelsWhenIdsAreEmpty() {
        // given
        Channel notice = new Channel(ChannelType.PUBLIC, "공지", null);
        Channel privateChannel = new Channel(ChannelType.PRIVATE, null, null);
        channelRepository.saveAllAndFlush(List.of(notice, privateChannel));

        // when
        List<Channel> channels = channelRepository.findAllByTypeOrIdIn(ChannelType.PUBLIC, List.of());

        // then
        assertThat(channels).extracting(Channel::getId).containsExactly(notice.getId());
    }
}
